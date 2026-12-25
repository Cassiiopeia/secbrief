package kr.suhsaechan.secbrief.application.notification;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.entity.HeldPush;
import kr.suhsaechan.secbrief.member.push.PushMessage;

/**
 * 방해 금지 시간이 끝난 기기 1대의 보류 푸시 > 보낼 메시지 1건
 * 1건이면 그 글 그대로, 여러 건이면 건수만 모은 1건 (긴급 소식은 기사 수, 공지는 공지 수로 셈)
 */
public final class QuietHoursDigestPolicy {

    static final String DIGEST_BODY = "알림함에서 한 번에 모아 볼 수 있어요";
    static final String DETAIL_DIGEST_BODY = "눌러서 한 번에 모아 볼 수 있어요";

    private QuietHoursDigestPolicy() {
    }

    /**
     * alertLevelArticleIds: 보류분 기사 중 KISA 경보단계 글 번호 (1건 그대로 보낼 때 경보단계 화면으로 열게, #87)
     * detailNotificationNumber: 모음을 눌러 열 상세 (없으면 알림함, #374)
     */
    public static PushMessage toPushMessage(String pushToken, List<HeldPush> heldPushes, Set<Long> alertLevelArticleIds,
                                            Map<Long, Long> numberByNotificationId, Long detailNotificationNumber) {
        if (heldPushes.size() == 1) {
            HeldPush heldPush = heldPushes.get(0);
            boolean isAlertLevelArticle = heldPush.getArticleId() != null && alertLevelArticleIds.contains(heldPush.getArticleId());
            return PushContent.from(heldPush, numberByNotificationId.get(heldPush.getNotificationId()),
                    isAlertLevelArticle).toPushMessage(pushToken);
        }
        int alertArticleCount = heldPushes.stream()
                .filter(heldPush -> heldPush.getNotificationKind() == NotificationKind.ALERT)
                .mapToInt(HeldPush::getArticleCount)
                .sum();
        int noticeCount = (int) heldPushes.stream()
                .filter(heldPush -> heldPush.getNotificationKind() == NotificationKind.NOTICE)
                .count();
        // 긴급 소식·공지 밖의 보류분 (관심 사안 새 소식·구독 CVE 변경)
        int followedCount = (int) heldPushes.stream()
                .filter(heldPush -> heldPush.getNotificationKind() != NotificationKind.ALERT
                        && heldPush.getNotificationKind() != NotificationKind.NOTICE)
                .count();
        return new PushMessage(pushToken, toDigestTitle(alertArticleCount, noticeCount, followedCount),
                detailNotificationNumber == null ? DIGEST_BODY : DETAIL_DIGEST_BODY,
                NotificationPushData.forQuietHoursDigest(alertArticleCount > 0, detailNotificationNumber),
                UrgentAlertPolicy.ANDROID_CHANNEL_ID);
    }

    /**
     * 모음 제목: 있는 종류만 "긴급 소식 N건, 공지사항 N건, 관심 사안 새 소식 N건" 순서
     */
    static String toDigestTitle(int alertArticleCount, int noticeCount, int followedCount) {
        List<String> parts = new ArrayList<>();
        if (alertArticleCount > 0) {
            parts.add("긴급 소식 " + alertArticleCount + "건");
        }
        if (noticeCount > 0) {
            parts.add("공지사항 " + noticeCount + "건");
        }
        if (followedCount > 0) {
            parts.add("관심 사안 새 소식 " + followedCount + "건");
        }
        String ending = "이 있었어요";
        if (parts.size() == 1 && alertArticleCount > 0) {
            ending = "이 들어왔어요";
        } else if (parts.size() == 1 && noticeCount > 0) {
            ending = "이 올라왔어요";
        }
        return "방해 금지 시간에 " + String.join(", ", parts) + ending;
    }
}
