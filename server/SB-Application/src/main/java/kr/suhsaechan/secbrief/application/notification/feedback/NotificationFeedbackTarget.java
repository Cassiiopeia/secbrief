package kr.suhsaechan.secbrief.application.notification.feedback;

import java.util.List;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;

/**
 * 피드백 대상 알림 기록: id, 종류 + 묶인 기사(알린 순서, 기사마다 알림 종류)
 */
public record NotificationFeedbackTarget(long notificationId, NotificationKind kind, List<NotifiedArticle> notifiedArticles) {

    /** 묶인 기사 1건: 기사 번호, 알림 종류 (관심 기술로 보낸 기사는 INTEREST) */
    public record NotifiedArticle(long articleId, AlertCategory alertCategory) {
    }
}
