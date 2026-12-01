package kr.suhsaechan.secbrief.advisory.paper;

import jakarta.persistence.Column;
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
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.summary.SummaryInputHash;
import kr.suhsaechan.secbrief.common.entity.BaseEntity;
import kr.suhsaechan.secbrief.common.text.TextTruncation;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 논문 1건 (#193): 서지 정보, 공식 출판처 링크, AI 요약 상태, 연구 분야, 숨김
 * 초록 원문은 요약 입력 전용 (CC0 출처만 요약 뒤에도 보관, API 로 내보내지 않음)
 */
@Entity
@Table(name = "paper")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Paper extends BaseEntity {

    // 요약 시도 상한 (넘으면 FAILED: 제목·링크만 공개 + 검토 큐)
    public static final int MAXIMUM_SUMMARY_ATTEMPT_COUNT = 3;
    // paper.summary_failure_reason, translated_title 열 길이
    private static final int MAXIMUM_FAILURE_REASON_LENGTH = 200;
    private static final int MAXIMUM_TRANSLATED_TITLE_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_id", nullable = false)
    private Source source;

    @Column(nullable = false, length = 200)
    private String externalId;

    @Column(length = 200)
    private String doi;

    @Column(nullable = false, length = 64)
    private String titleKey;

    @Column(nullable = false, length = 1000)
    private String title;

    @Column(length = MAXIMUM_TRANSLATED_TITLE_LENGTH)
    private String translatedTitle;

    @Column(nullable = false, length = 300)
    private String authorNames;

    @Column(nullable = false)
    private int authorCount;

    @Column(nullable = false, length = 200)
    private String venueName;

    @Column(nullable = false)
    private Instant publishedAt;

    @Column(nullable = false)
    private boolean isPublishedAtEstimated;

    @Column(nullable = false)
    private Instant collectedAt;

    @Column(nullable = false, length = 1000)
    private String landingUrl;

    @Column(length = 500)
    private String contentLicenseUrl;

    // 출판본 링크 (프리프린트와 같은 논문을 학회·학술지 출처에서 받았을 때)
    @Column(length = 1000)
    private String publishedVersionUrl;

    @Column(length = 200)
    private String publishedVersionVenueName;

    // 요약 입력 전용 (API 응답에 싣지 않음)
    @Column(columnDefinition = "text")
    private String abstractText;

    @Column(nullable = false)
    private boolean isAbstractRetained;

    @Column(length = 64)
    private String abstractHash;

    // 초록 다시 받기 마지막 시도 시각 (#221, 못 찾은 논문을 매번 다시 부르지 않게)
    private Instant abstractFetchAttemptedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PaperSummaryStatus summaryStatus;

    @Column(nullable = false)
    private int summaryAttemptCount;

    @Column(length = MAXIMUM_FAILURE_REASON_LENGTH)
    private String summaryFailureReason;

    @Column(columnDefinition = "text")
    private String summaryJson;

    private Instant summarizedAt;

    // 초록 없는 논문의 제목 분류 시각 (한국어 제목·분야만, 요약 없음)
    private Instant titleClassifiedAt;

    @Column(length = 32)
    private String topicCode;

    @Column(nullable = false)
    private boolean isTopicSetByAdmin;

    private Instant hiddenAt;

    /** 새 논문: 초록이 있으면 요약 대기, 없으면 제목·링크만 */
    public static Paper create(Source source, PaperDraft draft, Instant collectedAt) {
        Paper paper = new Paper();
        paper.source = source;
        paper.externalId = draft.externalId();
        paper.doi = draft.doi();
        paper.titleKey = draft.titleKey();
        paper.title = draft.title();
        paper.authorNames = draft.authorNames();
        paper.authorCount = draft.authorCount();
        paper.venueName = draft.venueName();
        // 밀리초까지만 (목록 커서가 밀리초 단위라 같은 값으로 비교되게)
        paper.publishedAt = draft.publishedAt().truncatedTo(ChronoUnit.MILLIS);
        paper.isPublishedAtEstimated = draft.isPublishedAtEstimated();
        paper.collectedAt = collectedAt.truncatedTo(ChronoUnit.MILLIS);
        paper.landingUrl = draft.landingUrl();
        paper.contentLicenseUrl = draft.contentLicenseUrl();
        paper.summaryStatus = PaperSummaryStatus.NO_ABSTRACT;
        paper.fillAbstract(draft);
        return paper;
    }

    /**
     * 같은 논문을 다른 출처에서 받음: 초록이 없던 행은 초록을 채워 요약 대기로, 프리프린트에는 출판본 링크
     * @return 바뀐 것이 있는지 (수집 기록의 합친 수)
     */
    public boolean mergeFrom(PaperDraft draft) {
        boolean isChanged = fillMissingAbstract(draft);
        boolean isPublishedVersionOfThis = !draft.isPreprint() && !draft.landingUrl().equals(landingUrl);
        if (publishedVersionUrl == null && isPublishedVersionOfThis) {
            this.publishedVersionUrl = draft.landingUrl();
            this.publishedVersionVenueName = draft.venueName();
            isChanged = true;
        }
        if (doi == null && draft.doi() != null) {
            this.doi = draft.doi();
            isChanged = true;
        }
        return isChanged;
    }

    /**
     * 초록 없음 행에 받은 초록 채우기 > 요약 대기 (다른 출처 병합, 같은 출처 다시 수집 공통, #221)
     * @return 채웠는지
     */
    public boolean fillMissingAbstract(PaperDraft draft) {
        if (summaryStatus != PaperSummaryStatus.NO_ABSTRACT || abstractText != null || !draft.hasAbstract()) {
            return false;
        }
        fillAbstract(draft);
        return true;
    }

    /**
     * 초록 다시 받기 결과 (#221): 시도 시각 기록 > 받은 초록이 있고 비어 있던 행만 채움 (초록 없음이었으면 요약 대기)
     * 요약이 끝난 행은 초록만 채우고 상태는 그대로 (관리자 다시 요약이 대기로 바꿈)
     * @param usableAbstractText 정리 끝난 초록 (못 찾았으면 null)
     * @return 채웠는지
     */
    public boolean fillFetchedAbstract(String usableAbstractText, Instant attemptedAt) {
        this.abstractFetchAttemptedAt = attemptedAt;
        if (usableAbstractText == null || abstractText != null) {
            return false;
        }
        this.abstractText = usableAbstractText;
        this.abstractHash = SummaryInputHash.of(usableAbstractText);
        if (summaryStatus == PaperSummaryStatus.NO_ABSTRACT) {
            this.summaryStatus = PaperSummaryStatus.PENDING;
            this.summaryAttemptCount = 0;
        }
        return true;
    }

    /** 요약 성공: 한국어 제목·요약·분야(관리자가 정한 분야는 유지) > 완료, 보관하지 않는 초록은 지움 */
    public void recordSummarySuccess(String translatedTitle, PaperSummary summary, String aiTopicCode, Instant summarizedAt) {
        this.translatedTitle = translatedTitle == null
                ? null
                : TextTruncation.truncateKeepingSurrogatePairs(translatedTitle, MAXIMUM_TRANSLATED_TITLE_LENGTH);
        this.summaryJson = PaperSummaryJson.toJson(summary);
        if (!isTopicSetByAdmin && aiTopicCode != null) {
            this.topicCode = aiTopicCode;
        }
        this.summaryStatus = PaperSummaryStatus.DONE;
        this.summaryFailureReason = null;
        this.summarizedAt = summarizedAt;
        clearAbstractUnlessRetained();
    }

    /** 초록 없는 논문 제목 분류 (한국어 제목·분야, 관리자가 정한 분야는 유지) */
    public void recordTitleClassification(String translatedTitle, String aiTopicCode, Instant classifiedAt) {
        if (translatedTitle != null) {
            this.translatedTitle = TextTruncation.truncateKeepingSurrogatePairs(translatedTitle, MAXIMUM_TRANSLATED_TITLE_LENGTH);
        }
        if (!isTopicSetByAdmin && aiTopicCode != null) {
            this.topicCode = aiTopicCode;
        }
        this.titleClassifiedAt = classifiedAt;
    }

    /**
     * 요약 실패 1회: 시도 횟수 +1, 상한에 닿으면 FAILED (초록은 검토가 끝날 때까지 둠: 다시 요약할 수 있게)
     * @return 이번 실패로 FAILED 가 됐는지 (검토 큐에 올릴지)
     */
    public boolean recordSummaryFailure(String failureReason) {
        this.summaryAttemptCount++;
        this.summaryFailureReason = failureReason == null
                ? null
                : TextTruncation.truncateKeepingSurrogatePairs(failureReason, MAXIMUM_FAILURE_REASON_LENGTH);
        if (summaryAttemptCount >= MAXIMUM_SUMMARY_ATTEMPT_COUNT) {
            this.summaryStatus = PaperSummaryStatus.FAILED;
            return true;
        }
        return false;
    }

    /** 다시 요약 (관리자): 초록이 남아 있을 때만, 시도 횟수 0부터 */
    public boolean requestResummary() {
        if (abstractText == null) {
            return false;
        }
        this.summaryStatus = PaperSummaryStatus.PENDING;
        this.summaryAttemptCount = 0;
        this.summaryFailureReason = null;
        return true;
    }

    /** 요약 없이 제목·링크만으로 확정 (검토 처리): 보관하지 않는 초록은 지움 */
    public void settleWithoutSummary() {
        if (summaryStatus == PaperSummaryStatus.PENDING) {
            this.summaryStatus = PaperSummaryStatus.FAILED;
        }
        clearAbstractUnlessRetained();
    }

    public void hide(Instant hiddenAt) {
        this.hiddenAt = hiddenAt;
    }

    public void show() {
        this.hiddenAt = null;
    }

    /** 관리자가 분야 지정 (다시 요약해도 AI 분야로 덮지 않음) */
    public void changeTopicByAdmin(String topicCode) {
        this.topicCode = topicCode;
        this.isTopicSetByAdmin = true;
    }

    public boolean isHidden() {
        return hiddenAt != null;
    }

    public boolean hasAbstractText() {
        return abstractText != null;
    }

    public Optional<PaperSummary> findSummary() {
        return summaryStatus == PaperSummaryStatus.DONE ? PaperSummaryJson.fromJson(summaryJson) : Optional.empty();
    }

    /** 표시 제목: 한국어 제목, 없으면 원문 제목 */
    public String getDisplayTitle() {
        return translatedTitle != null ? translatedTitle : title;
    }

    // 초록 채우기 (해시·보관 여부·라이선스 함께), 초록이 있으면 요약 대기
    private void fillAbstract(PaperDraft draft) {
        if (!draft.hasAbstract()) {
            return;
        }
        this.abstractText = draft.abstractText();
        this.abstractHash = draft.abstractHash();
        this.isAbstractRetained = draft.isAbstractRetained();
        if (contentLicenseUrl == null) {
            this.contentLicenseUrl = draft.contentLicenseUrl();
        }
        this.summaryStatus = PaperSummaryStatus.PENDING;
        this.summaryAttemptCount = 0;
    }

    private void clearAbstractUnlessRetained() {
        if (!isAbstractRetained) {
            this.abstractText = null;
        }
    }
}
