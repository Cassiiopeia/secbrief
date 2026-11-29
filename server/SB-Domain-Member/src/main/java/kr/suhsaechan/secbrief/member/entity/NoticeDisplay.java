package kr.suhsaechan.secbrief.member.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import kr.suhsaechan.secbrief.member.constant.NoticeDisplayStatus;
import kr.suhsaechan.secbrief.member.constant.NoticeTargetPlatform;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 공지 1건의 표시 설정: 모달(노출 기간·우선순위·대상·내용 판), 이미지, 버튼(글자·앱 화면), 모달 집계
 * 웹 주소 버튼은 notification.link_url (이전 앱 빌드의 "자세히 보기"와 같은 값), 행이 없는 공지는 defaultsFor 값으로 읽음
 */
@Entity
@Table(name = "notice_display")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NoticeDisplay {

    // 내용 판 첫 값
    public static final int FIRST_CONTENT_VERSION = 1;

    @Id
    private Long notificationId;

    @Column(nullable = false)
    private boolean isModalEnabled;

    private Instant displayStartsAt;

    private Instant displayEndsAt;

    @Column(nullable = false)
    private int priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private NoticeTargetPlatform targetPlatform;

    @Column(nullable = false)
    private int contentVersion;

    @Column(length = 200)
    private String imageObjectKey;

    private Integer imageWidth;

    private Integer imageHeight;

    @Column(length = 200)
    private String imageAltText;

    @Column(length = 40)
    private String ctaLabel;

    @Column(length = 200)
    private String ctaAppRoute;

    @Column(nullable = false)
    private long modalShownCount;

    @Column(nullable = false)
    private long modalClosedCount;

    @Column(nullable = false)
    private long modalSnoozedCount;

    @Column(nullable = false)
    private long modalCtaTappedCount;

    /**
     * 기본값: 모달 꺼짐, 우선순위 0, 전체 대상, 판 1, 이미지·버튼 없음, 집계 0
     */
    public static NoticeDisplay defaultsFor(long notificationId) {
        NoticeDisplay noticeDisplay = new NoticeDisplay();
        noticeDisplay.notificationId = notificationId;
        noticeDisplay.targetPlatform = NoticeTargetPlatform.ALL;
        noticeDisplay.contentVersion = FIRST_CONTENT_VERSION;
        return noticeDisplay;
    }

    /**
     * 모달 설정: 켜기, 노출 기간 [시작, 끝) (밀리초까지), 우선순위, 대상 플랫폼
     */
    public void changeModal(boolean isModalEnabled, Instant displayStartsAt, Instant displayEndsAt, int priority,
                            NoticeTargetPlatform targetPlatform) {
        this.isModalEnabled = isModalEnabled;
        this.displayStartsAt = displayStartsAt == null ? null : displayStartsAt.truncatedTo(ChronoUnit.MILLIS);
        this.displayEndsAt = displayEndsAt == null ? null : displayEndsAt.truncatedTo(ChronoUnit.MILLIS);
        this.priority = priority;
        this.targetPlatform = targetPlatform;
    }

    /**
     * 버튼: 글자(없으면 앱 기본), 앱 화면 경로 (웹 주소 버튼이면 null)
     */
    public void changeCallToAction(String ctaLabel, String ctaAppRoute) {
        this.ctaLabel = ctaLabel;
        this.ctaAppRoute = ctaAppRoute;
    }

    /**
     * 이미지 바꾸기·빼기 (빼면 키·크기 모두 null)
     */
    public void changeImage(String imageObjectKey, Integer imageWidth, Integer imageHeight) {
        this.imageObjectKey = imageObjectKey;
        this.imageWidth = imageObjectKey == null ? null : imageWidth;
        this.imageHeight = imageObjectKey == null ? null : imageHeight;
    }

    public void changeImageAltText(String imageAltText) {
        this.imageAltText = imageAltText;
    }

    /**
     * 내용 판 +1: 앱에서 "일주일간 보지 않기"를 누른 사람에게도 다시 보임
     */
    public void increaseContentVersion() {
        this.contentVersion++;
    }

    /**
     * 노출 시작 전인지 (앱 알림함·상세·모달 모두 이 시각부터 보임, 비우면 바로)
     */
    public boolean isScheduledAt(Instant now) {
        return displayStartsAt != null && now.isBefore(displayStartsAt);
    }

    public boolean hasImage() {
        return imageObjectKey != null;
    }

    /**
     * 지금 노출 상태: 시작 전 > 예약 (모달과 무관, 알림함에서도 숨김), 모달 꺼짐 > 알림함만, 끝 지남 > 끝남, 그 밖 > 노출 중
     */
    public NoticeDisplayStatus toDisplayStatus(Instant now) {
        if (isScheduledAt(now)) {
            return NoticeDisplayStatus.SCHEDULED;
        }
        if (!isModalEnabled) {
            return NoticeDisplayStatus.INBOX_ONLY;
        }
        if (displayEndsAt != null && !now.isBefore(displayEndsAt)) {
            return NoticeDisplayStatus.ENDED;
        }
        return NoticeDisplayStatus.SHOWING;
    }
}
