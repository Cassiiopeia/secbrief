package kr.suhsaechan.secbrief.application.sourcechange;

import java.time.Instant;
import java.util.Optional;
import java.util.stream.Stream;
import kr.suhsaechan.secbrief.advisory.change.ArticleChange;
import kr.suhsaechan.secbrief.advisory.change.ArticleChangeRepository;
import kr.suhsaechan.secbrief.advisory.change.NvdRecordChangePolicy;
import kr.suhsaechan.secbrief.advisory.change.NvdRecordRefresh;
import kr.suhsaechan.secbrief.advisory.collector.NvdCveRecord;
import kr.suhsaechan.secbrief.advisory.collector.NvdResponseParser;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.policy.ArticleDraft;
import kr.suhsaechan.secbrief.advisory.policy.ArticleNormalizer;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * NVD 기록 1건을 우리 NVD 기사 1건에 반영 (건마다 짧은 트랜잭션 + 행 잠금: 수집 병합·요약 기록과 같은 행을 덮지 않게)
 * 이미 반영한 수정 시각 > 건너뜀, 수집과 같은 정규화로 초안 > 비교 규칙 > 기사 갱신 > 변경 이력 저장
 */
@Component
@RequiredArgsConstructor
public class NvdRecordApplier {

    private final ArticleRepository articleRepository;
    private final ArticleChangeRepository articleChangeRepository;

    @Transactional
    public NvdRecordApplyResult apply(Long articleId, NvdCveRecord record, Source nvdSource, Instant detectedAt) {
        Article article = articleRepository.findByIdForUpdate(articleId).orElseThrow();
        if (!article.getSourceChangeState().isNewerThanApplied(record.lastModifiedAt())) {
            return NvdRecordApplyResult.UNCHANGED;
        }
        Optional<ArticleDraft> recordDraft =
                ArticleNormalizer.normalize(NvdResponseParser.toCollectedArticle(record), nvdSource, detectedAt);
        if (recordDraft.isEmpty()) {
            return NvdRecordApplyResult.UNCHANGED;
        }
        NvdRecordRefresh refresh = NvdRecordChangePolicy.plan(article, recordDraft.get(), record);
        boolean isRefreshRequested = article.applyNvdRecordRefresh(refresh, record.lastModifiedAt(), detectedAt);
        saveChanges(article, refresh, record, detectedAt);
        return new NvdRecordApplyResult(!refresh.visibleChanges().isEmpty(), refresh.isNewlyWithdrawn(),
                isRefreshRequested, refresh.isFactOnlyChange());
    }

    // 화면 변경 + 첫 채우기 변경 (출처 코드는 NVD, 원문 수정 시각 함께)
    private void saveChanges(Article article, NvdRecordRefresh refresh, NvdCveRecord record, Instant detectedAt) {
        String sourceCode = article.getSource().getCode();
        Stream.concat(
                refresh.visibleChanges().stream().map(change ->
                        ArticleChange.of(article.getId(), change, sourceCode, record.lastModifiedAt(), false, detectedAt)),
                refresh.backfillChanges().stream().map(change ->
                        ArticleChange.of(article.getId(), change, sourceCode, record.lastModifiedAt(), true, detectedAt))
        ).forEach(articleChangeRepository::save);
    }
}
