package kr.suhsaechan.secbrief.advisory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import kr.suhsaechan.secbrief.advisory.change.NvdRecordRefresh;
import kr.suhsaechan.secbrief.advisory.classification.ArticleClassification;
import kr.suhsaechan.secbrief.advisory.constant.ArticleImportance;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.constant.SummaryStatus;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactJson;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactLabel;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactPolicy;
import kr.suhsaechan.secbrief.advisory.policy.ArticleDraft;
import kr.suhsaechan.secbrief.advisory.policy.ArticleImportancePolicy;
import kr.suhsaechan.secbrief.advisory.policy.ArticleUrgencyPolicy;
import kr.suhsaechan.secbrief.advisory.summary.AffectedVersionRangePolicy;
import kr.suhsaechan.secbrief.advisory.summary.ArticleBrief;
import kr.suhsaechan.secbrief.advisory.summary.FactVersionSentencePolicy;
import kr.suhsaechan.secbrief.common.entity.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;

/**
 * 수집한 기사 1건: 제목, 원문 링크, 게시자, 게시일, 주제·중요도·키워드, AI 처리 상태, 분류·대표 이미지·요약 상태, 사실 값, 원문 변경·EPSS (본문은 저장 안 함)
 * 생성 > CVE 병합(KEV 표시, NVD 링크로 교체) > AI 결과 반영 순으로 상태가 바뀜, 대표 이미지·요약은 따로 대기 > 저장, 원문이 바뀌면 변경 추적이 규칙으로 갱신
 */
@Entity
@Table(name = "article")
// 바뀐 열만 UPDATE: 수집 병합·AI 기록·알림 표시가 같은 행을 따로 고쳐도 서로의 열을 덮지 않게
@DynamicUpdate
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Article extends BaseEntity {

    // 새로 수집한 소식을 알리는 범위: 게시일, 늦게 검토되면 검토일 (3일보다 오래된 소식은 알리지 않음, 뒤늦은 KEV 등재는 따로 알림)
    public static final Duration URGENT_ALERT_FRESH_DURATION = Duration.ofDays(3);
    // AI 판단(중요도·분야)을 기다리는 시간: 넘으면 규칙만으로 분류·알림 판정 (#97, AI 틱 5분 x 여러 번 + 밀린 분량 여유)
    public static final Duration AI_JUDGEMENT_HOLD_DURATION = Duration.ofMinutes(60);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 즉시 로딩: 중요도 하한·응답의 출처 코드가 트랜잭션 밖에서도 출처를 읽음 (목록은 default_batch_fetch_size 로 묶어 조회)
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "source_id", nullable = false)
    private Source source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ArticleKind kind;

    // 원문 제목 (정리 후 500자 이내)
    @Column(nullable = false, length = 500)
    private String title;

    @Column(nullable = false, unique = true, length = 1000)
    private String originalUrl;

    @Column(nullable = false, length = 100)
    private String publisherName;

    @Column(nullable = false)
    private Instant publishedAt;

    // 게시일보다 늦게 출처 목록에 뜬 시각 (GHSA 검토일), 같거나 이르면 null
    private Instant listedAt;

    // 출처가 게시일을 안 주거나 미래 시각이라 수집 시각으로 대체함
    @Column(nullable = false)
    private boolean isPublishedAtEstimated;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ArticleRegion region;

    // 중요도: AI 판단과 규칙 하한(ArticleImportancePolicy) 중 높은 쪽
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ArticleImportance importance;

    // AI 제목 분석: 주제·번역 제목·회사·제품 이름·키워드, 처리 상태·시도 횟수
    @Embedded
    private ArticleAiAnalysisState aiAnalysisState;

    // CVE 항목만 값 있음 (KEV·NVD·GHSA 병합 기준)
    @Column(unique = true, length = 32)
    private String cveId;

    // NVD 기본 점수 (v3.1 우선, 없으면 v4.0)
    @Column(precision = 3, scale = 1)
    private BigDecimal cvssScore;

    // 점수 버전 (예: 3.1, 4.0)
    @Column(length = 8)
    private String cvssVersion;

    // CISA KEV 등재 여부
    @Column(nullable = false)
    private boolean isKev;

    // 같은 CVE의 대표 링크가 NVD로 바뀌어도 CISA 원문 등재일은 유지
    @Column(name = "kev_added_date")
    private LocalDate kevAddedDate;

    // 긴급: CVSS 9.0 이상, KEV 등재, KISA 공지 제목에 '긴급', KISA 경보단계 '상향' (ArticleUrgencyPolicy)
    @Column(nullable = false)
    private boolean isUrgent;

    @Column(nullable = false)
    private Instant collectedAt;

    // 알림 처리 시각 (null: 알림 판정 대기, 긴급 아님도 관심 기술 판정을 거침, 받을 기기가 없어도 처리하면 채움)
    private Instant urgentNotifiedAt;

    // 분야·생태계·제품·패키지·주요·분류 시각
    @Embedded
    private ArticleClassificationState classificationState;

    // 대표 이미지 주소·저장 상태
    @Embedded
    private ArticleImageState imageState;

    // 원문 데이터의 사실 값 (JSON 배열 [{label, value}], 없으면 null): 수집기가 채우고 AI 를 거치지 않음
    @Column(name = "source_facts", columnDefinition = "text")
    private String sourceFactsJson;

    // AI 요약 입력·결과·상태 (앱 안 상세)
    @Embedded
    private ArticleSummaryState summaryState;

    // 원문 변경 반영 상태: 원문 수정 시각, 화면 변경 시각, 철회 (#153, 모두 null 인 행은 getter 가 빈 상태로)
    @Embedded
    private ArticleSourceChangeState sourceChangeState;

    // FIRST EPSS 점수·백분위·기준일 (#153, 모두 null 인 행은 getter 가 빈 상태로)
    @Embedded
    private ArticleEpssState epssState;

    /** 새 기사: 주제 GENERAL, 중요도 규칙 하한, AI 대기(PENDING), 번역 없음, 이미지 주소·요약 입력이 있으면 각각 대기(PENDING) 없으면 NONE */
    public static Article create(Source source, ArticleDraft draft, Instant collectedAt) {
        Article article = new Article();
        article.source = source;
        article.kind = draft.kind();
        article.region = draft.region();
        article.originalUrl = draft.originalUrl();
        article.cveId = draft.cveId();
        article.isKev = draft.isKev();
        article.isUrgent = draft.isUrgent();
        article.collectedAt = collectedAt;
        article.classificationState = ArticleClassificationState.unclassified();
        article.aiAnalysisState = ArticleAiAnalysisState.pending();
        article.applyLinkFields(draft);
        article.resetAiState();
        article.imageState = ArticleImageState.ofSourceUrl(draft.imageSourceUrl());
        article.listedAt = draft.listedAt() != null && draft.listedAt().isAfter(article.publishedAt) ? draft.listedAt() : null;
        // 목록에 뜬 지 오래된 소식은 처음 수집해도 알리지 않음 (첫 수집 분량·예전 경보단계 공지)
        if (article.isOldAtCollection()) {
            article.urgentNotifiedAt = collectedAt;
        }
        article.sourceFactsJson = SourceFactJson.toJson(draft.sourceFacts());
        article.summaryState = ArticleSummaryState.ofSourceText(draft.sourceText());
        return article;
    }

    /** 처음 수집할 때 이미 오래된 소식인지: 출처 목록에 뜬 시각(없으면 게시일)이 알림 범위 밖 */
    public boolean isOldAtCollection() {
        Instant appearedAt = listedAt != null ? listedAt : publishedAt;
        return appearedAt.isBefore(collectedAt.minus(URGENT_ALERT_FRESH_DURATION));
    }

    /**
     * KEV 등재 표시 (등재는 곧 긴급)
     * 고위험으로 이미 알린 취약점도 악용 확인은 새 소식이라 알림 대기로 되돌림
     */
    public void markKev() {
        this.isKev = true;
        this.isUrgent = true;
        this.urgentNotifiedAt = null;
        this.importance = ArticleImportance.higherOf(this.importance, toImportanceFloor());
        classificationState.markNotable();
    }

    public boolean recordKevAddedDate(LocalDate date) {
        if (Objects.equals(kevAddedDate, date)) {
            return false;
        }
        this.kevAddedDate = date;
        return true;
    }

    /** 긴급 표시 (병합 시 기존 || 새 값) */
    public void markUrgent() {
        this.isUrgent = true;
    }

    /**
     * KEV·GHSA 행 > NVD 링크·게시자·제목·점수로 교체 (NVD 가 링크 원본)
     * 제목이 바뀌므로 AI 결과를 비우고 다시 대기 (KEV 표시·긴급·대표 이미지는 유지)
     */
    public void replaceLinkWithNvd(Source nvdSource, ArticleDraft nvdDraft) {
        this.source = nvdSource;
        this.originalUrl = nvdDraft.originalUrl();
        this.isUrgent = this.isUrgent || nvdDraft.isUrgent();
        applyLinkFields(nvdDraft);
        resetAiState();
        // 사실 값: NVD 가 준 라벨만 NVD 값으로 (KEV·GHSA 고유 값 유지), 요약: NVD 설명이 있으면 그 글로 다시 대기
        this.sourceFactsJson = SourceFactJson.toJson(
                SourceFactPolicy.mergeReplacingLabels(getSourceFacts(), nvdDraft.sourceFacts()));
        if (nvdDraft.sourceText() != null) {
            summaryState.restart(nvdDraft.sourceText());
        }
    }

    /**
     * 관리자 다시 요약 (#129): 보여 줄 요약이 없는 행(실패·입력 없음)만 다시 받은 입력으로 대기 > 다음 요약 틱이 예산·하루 상한 안에서 요약
     * 반환: 대기로 바꿨는지 (요약이 있거나 이미 대기 중이면 false, 그대로 둠)
     */
    public boolean requestResummary(String refetchedSourceText) {
        if (!canResummarize()) {
            return false;
        }
        summaryState.restart(refetchedSourceText);
        return true;
    }

    /**
     * 의심 브리핑 다시 쓰기 (#164 검토 큐): 저장된 브리핑이 있는 행만 다시 받은 입력으로 대기 (지금 브리핑은 지움)
     * 새 브리핑은 저장 직후 다시 품질 점검. 반환: 대기로 바꿨는지 (브리핑이 없거나 이미 대기 중이면 false)
     */
    public boolean requestQualityRewrite(String refetchedSourceText) {
        if (!summaryState.hasStoredBrief()) {
            return false;
        }
        summaryState.restart(refetchedSourceText);
        return true;
    }

    /**
     * 관리자 다시 요약 대상인지: 실패(FAILED)·입력 없음(NONE)·버전 경계가 사실 값과 어긋난 브리핑(DONE)
     * (그 밖의 보이는 요약과 대기 중인 행은 제외)
     */
    public boolean canResummarize() {
        return summaryState.getStatus() == SummaryStatus.FAILED || summaryState.getStatus() == SummaryStatus.NONE
                || hasMismatchedVersionBounds();
    }

    private boolean hasMismatchedVersionBounds() {
        if (summaryState.getStatus() != SummaryStatus.DONE) {
            return false;
        }
        List<SourceFact> sourceFacts = getSourceFacts();
        return summaryState.getBrief().affected().stream()
                .anyMatch(affectedTarget -> AffectedVersionRangePolicy
                        .findMismatchFragment(affectedTarget.toLegacyKeyPoint(), sourceFacts).isPresent());
    }

    /**
     * 요약 먼저 할 기사인지: 긴급·KEV·CVSS 9.0 이상·HEADLINE 중 하나 (하루 상한 남겨 둔 몫을 쓰는 기사, #252)
     * 긴급 표시는 기간이 지나면 꺼지므로 KEV·점수를 따로 봄. ArticleRepository.findSummaryTargets 정렬과 같은 조건
     */
    public boolean isHighPriorityForSummary() {
        boolean isCriticalScore = cvssScore != null
                && cvssScore.compareTo(ArticleUrgencyPolicy.URGENT_CVSS_THRESHOLD) >= 0;
        return isUrgent || isKev || isCriticalScore || importance == ArticleImportance.HEADLINE;
    }

    /**
     * 이미 있는 기사에 다시 수집한 값 받기 (같은 CVE 병합, 같은 링크 재수집): 사실 값은 없는 라벨만 추가,
     * 요약 입력·이미지 주소는 없던(NONE) 행만 받아 대기로. 반환: 바뀐 것이 있는지
     */
    public boolean mergeSourceDetails(ArticleDraft draft) {
        String mergedSourceFactsJson = SourceFactJson.toJson(
                SourceFactPolicy.mergeKeepingExisting(getSourceFacts(), draft.sourceFacts()));
        boolean hasNewFacts = !Objects.equals(sourceFactsJson, mergedSourceFactsJson);
        boolean hasNewSourceText = summaryState.getStatus() == SummaryStatus.NONE && draft.sourceText() != null;
        this.sourceFactsJson = mergedSourceFactsJson;
        if (hasNewSourceText) {
            summaryState.restart(draft.sourceText());
        }
        boolean hasNewImageSourceUrl = imageState.attachSourceUrlIfNone(draft.imageSourceUrl());
        return hasNewFacts || hasNewSourceText || hasNewImageSourceUrl;
    }

    /** 원문 변경 상태 (열이 모두 null 이면 Hibernate 가 null 로 읽어 빈 상태로 바꿈) */
    public ArticleSourceChangeState getSourceChangeState() {
        if (sourceChangeState == null) {
            sourceChangeState = ArticleSourceChangeState.unchecked();
        }
        return sourceChangeState;
    }

    /** EPSS 값 (열이 모두 null 이면 빈 값) */
    public ArticleEpssState getEpssState() {
        if (epssState == null) {
            epssState = ArticleEpssState.empty();
        }
        return epssState;
    }

    /**
     * NVD 지금 값 반영 (변경 추적, AI 안 씀): 사실 값·점수 열 > 철회(알림 처리 표시·다시 요약 대기 해제) > 원문 설명(제목 + 다시 요약 대기 또는 해시 기준값)
     * > 원문 수정 시각 > 화면 변경 시각. 반환: 다시 요약을 요청했는지
     */
    public boolean applyNvdRecordRefresh(NvdRecordRefresh refresh, Instant recordModifiedAt, Instant detectedAt) {
        this.sourceFactsJson = SourceFactJson.toJson(refresh.refreshedFacts());
        this.cvssScore = refresh.cvssScore();
        this.cvssVersion = refresh.cvssVersion();
        if (refresh.isNewlyWithdrawn()) {
            getSourceChangeState().markWithdrawn(detectedAt);
            summaryState.cancelRefresh();
            // 아직 알리지 않았으면 알리지 않음
            if (urgentNotifiedAt == null) {
                this.urgentNotifiedAt = detectedAt;
            }
        }
        boolean isRefreshRequested = false;
        if (refresh.changedSourceText() != null) {
            if (refresh.changedTitle() != null) {
                // 제목이 바뀌면 AI 제목 분석·분류를 다시 (번역 제목의 버전도 원문을 따라가게)
                this.title = refresh.changedTitle();
                resetAiState();
            }
            isRefreshRequested = summaryState.acceptChangedSourceText(refresh.changedSourceText(), detectedAt);
        } else if (refresh.unchangedSourceText() != null) {
            summaryState.markInputHashBaseline(refresh.unchangedSourceText());
        }
        getSourceChangeState().recordSourceModifiedAt(recordModifiedAt);
        if (!refresh.visibleChanges().isEmpty()) {
            getSourceChangeState().markVisibleChange(detectedAt);
        }
        return isRefreshRequested;
    }

    /** 바뀐 원문으로 브리핑을 다시 쓴 시각을 화면 변경으로 (목록 업데이트 표시) */
    public void markBriefRewritten(Instant rewrittenAt) {
        getSourceChangeState().markVisibleChange(rewrittenAt);
    }

    /** EPSS 반영 (FIRST 원문 값 그대로) */
    public void applyEpss(BigDecimal epssScore, BigDecimal epssPercentile, LocalDate scoredOn) {
        getEpssState().apply(epssScore, epssPercentile, scoredOn);
    }

    /** 화면에 보일 브리핑: 영향 대상 조건·조치 버전 문장은 사실 값에서 만듦 (hasBrief·hasStoredBrief 일 때만 부름, #286) */
    public ArticleBrief getDisplayBrief() {
        return FactVersionSentencePolicy.toDisplayBrief(summaryState.getBrief(), getSourceFacts());
    }

    /** NVD 영향 버전 범위 사실 값만 교체 (채우기: 화면 변경·알림 없음). 반환: 바뀐 것이 있는지 */
    public boolean replaceAffectedVersionRanges(List<SourceFact> affectedRangeFacts) {
        List<SourceFact> replacedFacts = new ArrayList<>(getSourceFacts().stream()
                .filter(sourceFact -> !SourceFactLabel.AFFECTED_VERSION_RANGE.equals(sourceFact.label()))
                .toList());
        replacedFacts.addAll(affectedRangeFacts);
        String replacedJson = SourceFactJson.toJson(SourceFactPolicy.toStorableFacts(replacedFacts));
        if (Objects.equals(sourceFactsJson, replacedJson)) {
            return false;
        }
        this.sourceFactsJson = replacedJson;
        return true;
    }

    public List<SourceFact> getSourceFacts() {
        return SourceFactJson.toSourceFacts(sourceFactsJson);
    }

    /** AI 결과 반영: 주제 + 검증 통과한 번역·회사·제품 이름(없으면 null) + 중요도(규칙 하한보다 낮으면 하한) > DONE */
    public void applyAiAnalysis(String topic, String acceptedTranslatedTitle,
                                ArticleImportance aiImportance, String acceptedSubjectName) {
        aiAnalysisState.apply(topic, acceptedTranslatedTitle, acceptedSubjectName);
        this.importance = ArticleImportance.higherOf(aiImportance, toImportanceFloor());
    }

    /** AI 가 고른 분야 기록 (모르는 code 는 분류 단계가 버림) */
    public void changeAiFieldCode(String aiFieldCode) {
        classificationState.changeAiFieldCode(aiFieldCode);
    }

    /** 분류 결과 반영: 분야·생태계·제품·패키지·근거 + 주요 + 분류 시각 */
    public void applyClassification(ArticleClassification classification, boolean isNotable, Instant classifiedAt) {
        classificationState.apply(classification, isNotable, classifiedAt);
    }

    /** 분류 code 1개 빼기 (알림 오탐 처리, #165): 제품·생태계는 비우고 분야는 대체 code (other, 없으면 null) */
    public void removeClassificationCode(CatalogTagKind kind, String replacementFieldCode) {
        classificationState.removeCode(kind, replacementFieldCode);
    }

    /** 다시 분류 대기로 (관리자 다시 분류, 제목이 바뀜) */
    public void requestReclassification() {
        classificationState.requestReclassification();
    }

    /** 키워드 교체: 검증 통과한 목록으로 통째로 바꿈 (AI 결과 반영 때) */
    public void replaceKeywords(Collection<String> acceptedKeywords) {
        aiAnalysisState.replaceKeywords(acceptedKeywords);
    }

    /** AI 실패 기록: 주제 GENERAL·번역·키워드 없음·중요도 규칙 하한, 시도 3회째면 FAILED 아니면 PENDING 유지 */
    public void recordAiFailure() {
        aiAnalysisState.recordFailure();
        this.importance = toImportanceFloor();
    }

    // 출처마다 다른 표시 값 (제목, 게시자, 게시일, 점수)
    private void applyLinkFields(ArticleDraft draft) {
        this.title = draft.title();
        this.publisherName = draft.publisherName();
        this.publishedAt = draft.publishedAt();
        this.isPublishedAtEstimated = draft.isPublishedAtEstimated();
        this.cvssScore = draft.cvssScore();
        this.cvssVersion = draft.cvssVersion();
    }

    // 중요도 규칙 하한 (KEV 등재·KISA 긴급·경보 상향): AI 판단 전 값이자 AI 결과의 최소 단계
    private ArticleImportance toImportanceFloor() {
        return ArticleImportancePolicy.toImportanceFloor(source.getCode(), title, isKev);
    }

    private void resetAiState() {
        aiAnalysisState.restart();
        this.importance = toImportanceFloor();
        classificationState.resetForNewTitle();
    }

    /** 분야를 AI 로 다시 고르게 AI 대기로 되돌림 (백필: 분야 열이 생기기 전에 AI 를 마친 행) */
    public void requestAiFieldAnalysis() {
        aiAnalysisState.requestReanalysis();
        classificationState.requestReclassification();
    }
}
