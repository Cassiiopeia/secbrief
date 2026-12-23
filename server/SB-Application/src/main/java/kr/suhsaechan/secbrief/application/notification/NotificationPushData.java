package kr.suhsaechan.secbrief.application.notification;

import java.util.HashMap;
import java.util.Map;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;

/**
 * 푸시 data 키·값 단일 원본 (앱 mobile 의 알림 이동 규칙과 같아야 함)
 * 키 5개: notificationId, notificationKind, articleId(1건 알림만), targetTab(이전 앱용, 항상), targetScreen(경보단계 글 1건만, #87)
 */
public final class NotificationPushData {

    public static final String NOTIFICATION_ID_KEY = "notificationId";
    // ALERT, NOTICE, DIGEST(아침 요약), PAPER_DIGEST(논문 묶음, #193), FOLLOWED_STORY_UPDATE(관심 사안 새 소식, #240), CVE_CHANGE(구독 CVE 변경, #327), QUIET_HOURS_DIGEST
    public static final String NOTIFICATION_KIND_KEY = "notificationKind";
    public static final String ARTICLE_ID_KEY = "articleId";
    public static final String TARGET_TAB_KEY = "targetTab";
    // 기사 대신 열 화면 (모르는 이전 앱은 articleId 로 기사 상세)
    public static final String TARGET_SCREEN_KEY = "targetScreen";
    // targetScreen 값: 사이버위기 경보 화면 (앱 notification-target-route 와 같아야 함)
    public static final String TARGET_SCREEN_ALERT_LEVEL = "alertLevel";
    // 방해 금지 시간이 끝나고 보내는 모음 알림 (앱이 알림함을 엶)
    public static final String QUIET_HOURS_DIGEST_KIND = "QUIET_HOURS_DIGEST";
    // 장기 미사용 계정 정리 예정 알림 (#299, 알림함 기록 없음: 앱은 프로필 탭을 엶, 모르는 이전 앱은 오늘 탭)
    public static final String ACCOUNT_DELETION_NOTICE_KIND = "ACCOUNT_DELETION_NOTICE";
    // targetTab 값: 긴급 소식은 취약점 탭, 공지는 오늘 탭 (이전 앱은 vulnerability 가 아니면 오늘 탭을 엶)
    public static final String TARGET_TAB_VULNERABILITY = "vulnerability";
    public static final String TARGET_TAB_TODAY = "today";
    // targetTab 값: 논문 묶음은 논문 탭 (#193, 이전 앱은 vulnerability 가 아니면 오늘 탭을 엶)
    public static final String TARGET_TAB_PAPERS = "papers";

    private NotificationPushData() {
    }

    /**
     * 알림함 1건 > data (articleId 는 값 있을 때만, 경보단계 화면 이동 없음)
     */
    public static Map<String, String> forNotification(long notificationId, NotificationKind notificationKind,
                                                      Long articleId) {
        return forNotification(notificationId, notificationKind, articleId, false);
    }

    /**
     * 알림함 1건 > data (articleId 는 값 있을 때만, 경보단계 글 1건이면 targetScreen 도)
     */
    public static Map<String, String> forNotification(long notificationId, NotificationKind notificationKind,
                                                      Long articleId, boolean isAlertLevelArticle) {
        Map<String, String> pushData = new HashMap<>();
        pushData.put(NOTIFICATION_ID_KEY, String.valueOf(notificationId));
        pushData.put(NOTIFICATION_KIND_KEY, notificationKind.name());
        pushData.put(TARGET_TAB_KEY, toTargetTab(notificationKind));
        if (articleId != null) {
            pushData.put(ARTICLE_ID_KEY, String.valueOf(articleId));
        }
        if (articleId != null && isAlertLevelArticle) {
            pushData.put(TARGET_SCREEN_KEY, TARGET_SCREEN_ALERT_LEVEL);
        }
        return Map.copyOf(pushData);
    }

    /**
     * 방해 금지 시간 모음 알림 > data (공지만 모였으면 오늘 탭, 그 밖은 취약점 탭)
     * notificationId: 기기 전용 알림이 섞였을 때 열 상세 (#374, 이전 앱도 알림 상세로 엶)
     */
    public static Map<String, String> forQuietHoursDigest(boolean hasAlert, Long notificationId) {
        Map<String, String> pushData = new HashMap<>();
        pushData.put(NOTIFICATION_KIND_KEY, QUIET_HOURS_DIGEST_KIND);
        pushData.put(TARGET_TAB_KEY, hasAlert ? TARGET_TAB_VULNERABILITY : TARGET_TAB_TODAY);
        if (notificationId != null) {
            pushData.put(NOTIFICATION_ID_KEY, String.valueOf(notificationId));
        }
        return Map.copyOf(pushData);
    }

    /**
     * 계정 정리 예정 알림 > data (알림함·기사 번호 없음)
     */
    public static Map<String, String> forAccountDeletionNotice() {
        return Map.of(NOTIFICATION_KIND_KEY, ACCOUNT_DELETION_NOTICE_KIND, TARGET_TAB_KEY, TARGET_TAB_TODAY);
    }

    // 공지는 오늘 탭, 논문 묶음은 논문 탭, 알림·아침 요약은 취약점 탭
    private static String toTargetTab(NotificationKind notificationKind) {
        return switch (notificationKind) {
            case NOTICE -> TARGET_TAB_TODAY;
            case PAPER_DIGEST -> TARGET_TAB_PAPERS;
            case ALERT, DIGEST, FOLLOWED_STORY_UPDATE, CVE_CHANGE -> TARGET_TAB_VULNERABILITY;
        };
    }
}
