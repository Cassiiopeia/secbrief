package kr.suhsaechan.secbrief.member.feedback;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 의견·버그 제보 1건: 종류, 글, 회신 이메일, 앱·기기 기본값(거르기용), 진단 JSON, 사진, 처리 상태·메모
 * 시각은 밀리초까지만 저장 (관리자 표 정렬·비교가 같은 값으로 되게)
 */
@Entity
@Table(name = "feedback_report")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FeedbackReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 32)
    private String categoryCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private FeedbackStatus status;

    @Column(nullable = false, columnDefinition = "text")
    private String message;

    @Column(length = 254)
    private String replyEmail;

    @Column(nullable = false, length = 64)
    private String installationIdHash;

    @Column(nullable = false, length = 16)
    private String platform;

    @Column(nullable = false, length = 32)
    private String appVersion;

    @Column(length = 32)
    private String buildNumber;

    @Column(length = 32)
    private String osVersion;

    @Column(length = 80)
    private String deviceModel;

    @Column(length = 64)
    private String errorCode;

    @Column(length = 200)
    private String screenPath;

    @Column(columnDefinition = "text")
    private String diagnosticsJson;

    @Column(nullable = false)
    private int droppedImageCount;

    @Column(columnDefinition = "text")
    private String adminMemo;

    private Instant statusChangedAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "feedbackReport", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position asc")
    private List<FeedbackImage> images = new ArrayList<>();

    /**
     * 새 제보 (상태 NEW): 앱이 보낸 값은 부르는 쪽이 검증·정리한 뒤 넘김
     */
    public static FeedbackReport create(FeedbackReportDraft draft, Instant createdAt) {
        FeedbackReport report = new FeedbackReport();
        report.categoryCode = draft.categoryCode();
        report.status = FeedbackStatus.NEW;
        report.message = draft.message();
        report.replyEmail = draft.replyEmail();
        report.installationIdHash = draft.installationIdHash();
        report.platform = draft.platform();
        report.appVersion = draft.appVersion();
        report.buildNumber = draft.buildNumber();
        report.osVersion = draft.osVersion();
        report.deviceModel = draft.deviceModel();
        report.errorCode = draft.errorCode();
        report.screenPath = draft.screenPath();
        report.diagnosticsJson = draft.diagnosticsJson();
        report.droppedImageCount = draft.droppedImageCount();
        report.createdAt = createdAt.truncatedTo(ChronoUnit.MILLIS);
        report.updatedAt = report.createdAt;
        return report;
    }

    /**
     * 사진 붙이기 (올린 순서대로 0부터)
     */
    public void attachImages(List<StoredFeedbackImage> storedImages) {
        for (StoredFeedbackImage storedImage : storedImages) {
            images.add(FeedbackImage.create(this, images.size(), storedImage));
        }
    }

    /**
     * 상태·메모 바꾸기 (상태가 바뀔 때만 바뀐 시각 기록)
     */
    public void changeHandling(FeedbackStatus status, String adminMemo, Instant changedAt) {
        Instant truncatedChangedAt = changedAt.truncatedTo(ChronoUnit.MILLIS);
        if (this.status != status) {
            this.status = status;
            this.statusChangedAt = truncatedChangedAt;
        }
        this.adminMemo = adminMemo;
        this.updatedAt = truncatedChangedAt;
    }

    public boolean hasDiagnostics() {
        return diagnosticsJson != null;
    }
}
