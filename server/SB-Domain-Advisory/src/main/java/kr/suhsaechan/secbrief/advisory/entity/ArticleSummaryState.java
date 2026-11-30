package kr.suhsaechan.secbrief.advisory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.constant.SummaryStatus;
import kr.suhsaechan.secbrief.advisory.summary.ArticleBrief;
import kr.suhsaechan.secbrief.advisory.summary.ArticleBriefJson;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummary;
import kr.suhsaechan.secbrief.advisory.summary.SummaryInputHash;
import kr.suhsaechan.secbrief.advisory.summary.SummaryKeyPointJson;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 기사의 AI 요약 상태 (article 표의 요약 열 16개): 요약 입력, 브리핑 5개, 이전 구조 3개(요약·핵심 정리·대응 안내), 상태, 시도 횟수, 마지막 실패 사유, 입력 해시, 다시 요약 대기,
 * 숨김·품질 점검 시각 (#164)
 * 입력 있음(PENDING) > 브리핑 반영(DONE) 또는 3회 실패(FAILED), 끝나면 요약 입력을 비움 (본문을 보관하지 않음)
 * 원문 설명이 바뀐 DONE 행은 브리핑을 둔 채 다시 요약 대기(refreshRequestedAt) > 성공하면 교체, 실패하면 대기만 풂 (#153)
 * 이전 구조 3개는 브리핑에서 옮긴 값 (ArticleBrief.toLegacySummary): 이전 앱 빌드와 배포 전환·되돌리기 중의 이전 서버 버전이 읽음
 */
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ArticleSummaryState {

    // 요약 최대 시도 횟수 (넘으면 FAILED, 다시 부르지 않음)
    public static final int MAXIMUM_ATTEMPT_COUNT = 3;
    // 실패 사유 열 길이 (article.summary_failure_reason varchar(200))
    public static final int MAXIMUM_FAILURE_REASON_LENGTH = 200;

    // AI 요약 입력: 피드 요약문·공개 취약점 설명 (PENDING 동안만 값 있음)
    @Column(name = "source_text", columnDefinition = "text")
    private String sourceText;

    // 브리핑의 한 줄 결론 (값이 있으면 브리핑 구조의 글, 이전 구조만 있는 행은 null)
    @Column(name = "summary_one_line", length = 200)
    private String oneLine;

    // 브리핑: 무슨 일
    @Column(name = "summary_what_happened", length = 600)
    private String whatHappened;

    // 브리핑: 왜 중요 (입력에 영향이 적혀 있지 않으면 null)
    @Column(name = "summary_why_it_matters", length = 500)
    private String whyItMatters;

    // 브리핑: 영향 대상 (JSON 배열 [{target, detail}], ArticleBriefJson)
    @Column(name = "summary_affected", columnDefinition = "text")
    private String affectedJson;

    // 브리핑: 대응 (JSON 문자열 배열, ArticleBriefJson)
    @Column(name = "summary_actions", columnDefinition = "text")
    private String actionsJson;

    // 이전 구조의 요약 (브리핑이 있으면 한 줄 결론 + 무슨 일 + 왜 중요, DONE 일 때만 값 있음)
    @Column(name = "summary", length = 1500)
    private String summary;

    // 이전 구조의 핵심 정리 (JSON 문자열 배열, SummaryKeyPointJson, 브리핑이 있으면 영향 대상 줄)
    @Column(name = "summary_key_points", columnDefinition = "text")
    private String keyPointsJson;

    // 이전 구조의 대응 안내 (브리핑이 있으면 대응을 이은 글, 없으면 null)
    @Column(name = "summary_action_guide", length = 800)
    private String actionGuide;

    @Enumerated(EnumType.STRING)
    @Column(name = "summary_status", nullable = false, length = 16)
    private SummaryStatus status;

    @Column(name = "summary_attempt_count", nullable = false)
    private int attemptCount;

    // 마지막 실패 사유 (영어 고정 문구, 관리자 화면 전용): 성공·새 입력이면 비움 (#129)
    @Column(name = "summary_failure_reason", length = MAXIMUM_FAILURE_REASON_LENGTH)
    private String failureReason;

    // 요약 대상 입력의 해시 (SummaryInputHash, 예전 행은 null): 같은 입력이면 다시 요약하지 않음
    @Column(name = "summary_input_hash", length = 64)
    private String inputHash;

    // 원문 설명이 바뀌어 다시 요약 대기 (null: 대기 아님). 상태는 DONE 그대로라 이전 서버·앱은 이전 브리핑을 계속 보임
    @Column(name = "summary_refresh_requested_at")
    private Instant refreshRequestedAt;

    // 관리자가 브리핑을 숨긴 시각 (null: 보임). 숨기면 앱·공유 화면은 요약 없음과 같음 (원문 링크만, #164)
    @Column(name = "summary_hidden_at")
    private Instant hiddenAt;

    // 지금 브리핑의 마지막 품질 점검 시각 (null: 아직 점검 안 함, 새 브리핑이면 비움)
    @Column(name = "summary_quality_checked_at")
    private Instant qualityCheckedAt;

    /**
     * 새 기사: 요약 입력이 있으면 대기(PENDING), 없으면 NONE
     */
    static ArticleSummaryState ofSourceText(String sourceText) {
        ArticleSummaryState summaryState = new ArticleSummaryState();
        summaryState.restart(sourceText);
        return summaryState;
    }

    /**
     * 새 요약 입력으로 다시 대기 (null 이면 NONE): 이전 요약·시도 횟수 비움 (새 기사, NVD 링크 교체, 뒤늦게 받은 입력)
     */
    void restart(String newSourceText) {
        this.sourceText = newSourceText;
        applyBriefFields(null);
        applyLegacyFields(null);
        this.status = newSourceText == null ? SummaryStatus.NONE : SummaryStatus.PENDING;
        this.attemptCount = 0;
        this.failureReason = null;
        this.inputHash = SummaryInputHash.of(newSourceText);
        this.refreshRequestedAt = null;
        clearBriefMarks();
    }

    /**
     * 바뀐 원문 설명 받기 (변경 추적): 브리핑이 있으면(DONE) 두고 다시 요약 대기, 없으면 새 입력으로 다시 대기(restart)
     * 반환: 다시 요약을 요청했는지 (같은 해시·빈 입력은 false)
     */
    boolean acceptChangedSourceText(String changedSourceText, Instant requestedAt) {
        String changedInputHash = SummaryInputHash.of(changedSourceText);
        if (changedInputHash == null || changedInputHash.equals(inputHash)) {
            return false;
        }
        if (status != SummaryStatus.DONE) {
            restart(changedSourceText);
            return true;
        }
        this.sourceText = changedSourceText;
        this.inputHash = changedInputHash;
        // 마지막 변경 시각으로 다시 잼: 같은 날 여러 번 바뀌면 마지막 것 하나만 요약
        this.refreshRequestedAt = requestedAt;
        return true;
    }

    /** 해시가 없는 예전 행의 기준 해시 저장 (예전 입력을 다시 받을 수 없어 지금 원문을 기준으로) */
    void markInputHashBaseline(String currentSourceText) {
        if (inputHash == null) {
            this.inputHash = SummaryInputHash.of(currentSourceText);
        }
    }

    /** 다시 요약 대기 풀기 (철회, 다시 요약 실패): 브리핑·상태는 그대로 */
    void cancelRefresh() {
        if (refreshRequestedAt != null) {
            this.refreshRequestedAt = null;
            this.sourceText = null;
        }
    }

    /**
     * 브리핑 반영 (검증 통과분): 브리핑 열 5개 + 이전 구조 열 3개 > DONE, 요약 입력 비움
     */
    public void applyBrief(ArticleBrief acceptedBrief) {
        applyBriefFields(acceptedBrief);
        applyLegacyFields(acceptedBrief.toLegacySummary());
        this.status = SummaryStatus.DONE;
        this.sourceText = null;
        this.failureReason = null;
        this.refreshRequestedAt = null;
        clearBriefMarks();
    }

    /** 브리핑 숨김 (관리자, 앱은 원문 링크만): 브리핑 열은 그대로 둠 */
    public void hideBrief(Instant hiddenAt) {
        this.hiddenAt = hiddenAt;
    }

    /** 숨긴 브리핑 다시 보이기 */
    public void showBrief() {
        this.hiddenAt = null;
    }

    /** 지금 브리핑 품질 점검 끝 (의심 여부와 상관없이) */
    public void markQualityChecked(Instant checkedAt) {
        this.qualityCheckedAt = checkedAt;
    }

    // 새 브리핑·새 입력: 숨김·점검 표시는 이전 브리핑 것이라 비움
    private void clearBriefMarks() {
        this.hiddenAt = null;
        this.qualityCheckedAt = null;
    }

    private void applyBriefFields(ArticleBrief brief) {
        this.oneLine = brief == null ? null : brief.oneLine();
        this.whatHappened = brief == null ? null : brief.whatHappened();
        this.whyItMatters = brief == null ? null : brief.whyItMatters();
        this.affectedJson = brief == null ? null : ArticleBriefJson.toAffectedJson(brief.affected());
        this.actionsJson = brief == null ? null : ArticleBriefJson.toActionsJson(brief.actions());
    }

    private void applyLegacyFields(ArticleSummary legacySummary) {
        this.summary = legacySummary == null ? null : legacySummary.summary();
        this.keyPointsJson = legacySummary == null ? null : SummaryKeyPointJson.toJson(legacySummary.keyPoints());
        this.actionGuide = legacySummary == null ? null : legacySummary.actionGuide();
    }

    /**
     * 요약 실패 기록: 사유 저장(200자까지) > 시도 3회째면 FAILED + 요약 입력 비움, 아니면 PENDING 유지
     */
    public void recordFailure(String failureReason) {
        // 다시 요약은 1번만 (토큰): 실패하면 대기만 풀고 이전 브리핑·상태 유지
        if (refreshRequestedAt != null) {
            cancelRefresh();
            return;
        }
        this.failureReason = failureReason == null || failureReason.length() <= MAXIMUM_FAILURE_REASON_LENGTH
                ? failureReason : failureReason.substring(0, MAXIMUM_FAILURE_REASON_LENGTH);
        this.attemptCount++;
        if (attemptCount >= MAXIMUM_ATTEMPT_COUNT) {
            this.status = SummaryStatus.FAILED;
            this.sourceText = null;
        }
    }

    /** 화면에 보여 줄 요약이 있는지 (브리핑 또는 이전 구조, 관리자가 숨긴 요약은 false) */
    public boolean isSummarized() {
        return status == SummaryStatus.DONE && summary != null && hiddenAt == null;
    }

    public boolean isBriefHidden() {
        return hiddenAt != null;
    }

    /** 저장된 브리핑이 있는지 (숨김과 상관없이: 관리자 미리보기·품질 점검용) */
    public boolean hasStoredBrief() {
        return status == SummaryStatus.DONE && summary != null && oneLine != null && !oneLine.isBlank();
    }

    /** 요약을 기다리는지 (입력 있음 + 실패 3회 전). 입력 없음·실패는 false: 화면이 "준비 중"을 끝없이 보이지 않게 */
    public boolean isPending() {
        return status == SummaryStatus.PENDING;
    }

    /** 원문이 바뀌어 브리핑을 다시 쓰려고 기다리는지 (지금 브리핑은 바뀌기 전 원문 기준) */
    public boolean isRefreshPending() {
        return refreshRequestedAt != null;
    }

    /** 브리핑 구조의 글이 있는지 (이전 구조만 있는 행, 한 줄 결론이 빈 행은 false: 앱은 한 줄 결론이 없는 브리핑을 쓰지 않음) */
    public boolean hasBrief() {
        return isSummarized() && oneLine != null && !oneLine.isBlank();
    }

    /** 브리핑 (hasBrief·hasStoredBrief 일 때만 부름) */
    public ArticleBrief getBrief() {
        return new ArticleBrief(oneLine, whatHappened, whyItMatters,
                ArticleBriefJson.toAffectedTargets(affectedJson), ArticleBriefJson.toActions(actionsJson));
    }

    public List<String> getKeyPoints() {
        return SummaryKeyPointJson.toKeyPoints(keyPointsJson);
    }
}
