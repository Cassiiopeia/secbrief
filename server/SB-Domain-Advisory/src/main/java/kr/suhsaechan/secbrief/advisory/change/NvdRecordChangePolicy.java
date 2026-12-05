package kr.suhsaechan.secbrief.advisory.change;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.collector.NvdCveRecord;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactLabel;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactPolicy;
import kr.suhsaechan.secbrief.advisory.policy.ArticleDraft;
import kr.suhsaechan.secbrief.advisory.summary.SummaryInputHash;

/**
 * NVD 기사 <-> NVD 지금 값 비교 규칙 (AI 안 씀): 사실 값 6개, 점수 열, 철회, 원문 설명 > 갱신 계획
 * 비교 기준은 수집과 같은 정규화를 거친 초안 (제목·요약 입력·사실 값 정리 규칙 단일 원본)
 */
public final class NvdRecordChangePolicy {

    // NVD 가 주는 사실 값 라벨 6개 (비교·갱신 순서 = 화면 순서)
    public static final List<String> NVD_FACT_LABELS = List.of(
            SourceFactLabel.CVSS_SCORE, SourceFactLabel.CVSS_VERSION, SourceFactLabel.CVSS_VECTOR,
            SourceFactLabel.SEVERITY, SourceFactLabel.WEAKNESS, SourceFactLabel.AFFECTED_PRODUCT);

    private NvdRecordChangePolicy() {
    }

    /**
     * 갱신 계획: 사실 값(빠진 라벨은 기존 유지) > 점수 열(점수가 없으면 기존 유지) > 철회 > 원문 설명(철회면 보지 않음)
     */
    public static NvdRecordRefresh plan(Article article, ArticleDraft recordDraft, NvdCveRecord record) {
        List<SourceFact> existingFacts = article.getSourceFacts();
        // 영향 버전 범위는 지금 기록의 값만 (기록에서 빠지면 예전 값도 뺌, 변경 이력에는 남기지 않음)
        List<SourceFact> refreshedFacts = SourceFactPolicy.mergeReplacingLabels(
                withoutAffectedRanges(existingFacts), recordDraft.sourceFacts());
        boolean hasNoFactsBefore = existingFacts.isEmpty();

        // 사실 값 변경 (사실 값이 없던 예전 행: 점수·버전은 열 값과 비교해 화면 변경, 나머지는 첫 채우기)
        List<ArticleValueChange> visibleChanges = new ArrayList<>();
        List<ArticleValueChange> backfillChanges = new ArrayList<>();
        Map<String, String> existingValueByLabel = toValueByLabel(existingFacts);
        Map<String, String> refreshedValueByLabel = toValueByLabel(refreshedFacts);
        for (String label : NVD_FACT_LABELS) {
            String previousValue = existingValueByLabel.getOrDefault(label, toColumnValue(article, label));
            String currentValue = refreshedValueByLabel.get(label);
            if (currentValue == null || Objects.equals(previousValue, currentValue)) {
                continue;
            }
            ArticleValueChange valueChange = new ArticleValueChange(
                    ArticleChangeKind.fromFactLabel(label).orElseThrow(), previousValue, currentValue);
            boolean isBackfill = hasNoFactsBefore && previousValue == null;
            (isBackfill ? backfillChanges : visibleChanges).add(valueChange);
        }

        // 점수 열: NVD 가 점수를 줄 때만 바꿈
        BigDecimal cvssScore = record.hasCvssScore() ? recordDraft.cvssScore() : article.getCvssScore();
        String cvssVersion = record.hasCvssScore() ? recordDraft.cvssVersion() : article.getCvssVersion();

        // 철회: 설명은 철회 사유로 바뀌므로 보지 않음
        boolean isNewlyWithdrawn = record.isRejected() && !article.getSourceChangeState().isWithdrawn();
        if (isNewlyWithdrawn) {
            visibleChanges.add(ArticleValueChange.withoutValues(ArticleChangeKind.WITHDRAWN));
        }
        DescriptionChange descriptionChange = record.isRejected()
                ? DescriptionChange.UNCHANGED
                : toDescriptionChange(article, recordDraft);
        if (descriptionChange.isChanged()) {
            visibleChanges.add(ArticleValueChange.withoutValues(ArticleChangeKind.DESCRIPTION));
        }

        return new NvdRecordRefresh(visibleChanges, backfillChanges, refreshedFacts, cvssScore, cvssVersion,
                isNewlyWithdrawn, descriptionChange.changedTitle(), descriptionChange.changedSourceText(),
                descriptionChange.isChanged() ? null : recordDraft.sourceText());
    }

    /**
     * 원문 설명 변경 판정: 입력 해시가 있으면 해시 비교, 없는 예전 행은 같은 규칙으로 만든 제목 비교 (예전 입력을 다시 받을 수 없음)
     * 제목은 설명이 바뀌었고 글자가 다를 때만 바꿈
     */
    private static DescriptionChange toDescriptionChange(Article article, ArticleDraft recordDraft) {
        String recordSourceText = recordDraft.sourceText();
        if (recordSourceText == null) {
            return DescriptionChange.UNCHANGED;
        }
        String storedInputHash = article.getSummaryState().getInputHash();
        boolean isChanged = storedInputHash == null
                ? !recordDraft.title().equals(article.getTitle())
                : !storedInputHash.equals(SummaryInputHash.of(recordSourceText));
        if (!isChanged) {
            return DescriptionChange.UNCHANGED;
        }
        String changedTitle = recordDraft.title().equals(article.getTitle()) ? null : recordDraft.title();
        return new DescriptionChange(true, changedTitle, recordSourceText);
    }

    private static List<SourceFact> withoutAffectedRanges(List<SourceFact> sourceFacts) {
        return sourceFacts.stream()
                .filter(sourceFact -> !SourceFactLabel.AFFECTED_VERSION_RANGE.equals(sourceFact.label()))
                .toList();
    }

    // 사실 값이 없던 예전 행의 점수·버전 (열에는 있었음, 화면에 보이던 값)
    private static String toColumnValue(Article article, String label) {
        if (SourceFactLabel.CVSS_SCORE.equals(label) && article.getCvssScore() != null) {
            return article.getCvssScore().toPlainString();
        }
        if (SourceFactLabel.CVSS_VERSION.equals(label)) {
            return article.getCvssVersion();
        }
        return null;
    }

    private static Map<String, String> toValueByLabel(List<SourceFact> sourceFacts) {
        return sourceFacts.stream().collect(Collectors.toMap(SourceFact::label, SourceFact::value,
                (firstValue, laterValue) -> firstValue));
    }

    // 원문 설명 변경 판정 결과 (바뀌지 않았으면 제목·입력 null)
    private record DescriptionChange(boolean isChanged, String changedTitle, String changedSourceText) {
        static final DescriptionChange UNCHANGED = new DescriptionChange(false, null, null);
    }
}
