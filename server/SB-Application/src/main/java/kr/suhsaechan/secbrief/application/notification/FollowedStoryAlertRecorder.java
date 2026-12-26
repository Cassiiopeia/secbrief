package kr.suhsaechan.secbrief.application.notification;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.member.account.AccountFollowedArticleRepository;
import kr.suhsaechan.secbrief.member.account.FollowedStoryAlertCandidate;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.entity.NotificationArticle;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSendStatus;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관심 사안 후속 알림 기록: 기기 전용 FOLLOWED_STORY_UPDATE 기록 저장, 발송 결과 반영(전부 실패: 기록 취소, 그 밖: 알림 시각 표시)
 */
@Component
@RequiredArgsConstructor
public class FollowedStoryAlertRecorder {

    static final String TITLE = "관심 사안에 새 소식이 있어요";

    private final NotificationRepository notificationRepository;
    private final AccountFollowedArticleRepository accountFollowedArticleRepository;
    private final PushDeliveryRecorder pushDeliveryRecorder;

    /** 기록 저장 > 그 기록의 푸시 글: 가장 최근 기사 1건으로 열고, 새 기사가 여럿이면 "외 N건" */
    @Transactional
    public PushContent saveNotification(long pushDeviceId, Article latestArticle, int newArticleCount, Instant createdAt) {
        String body = UrgentAlertPolicy.toDisplayTitle(latestArticle)
                + (newArticleCount > 1 ? " 외 " + (newArticleCount - 1) + "건" : "");
        Notification notification = NotificationRepository.saveForDevice(notificationRepository, Notification.createForDevice(
                NotificationKind.FOLLOWED_STORY_UPDATE, pushDeviceId, AlertCategory.INTEREST, TITLE, body,
                List.of(new NotificationArticle(0, latestArticle.getId(), AlertCategory.INTEREST)), createdAt));
        return new PushContent(notification.getId(), notification.getExposedNumber(), NotificationKind.FOLLOWED_STORY_UPDATE, TITLE, body,
                latestArticle.getId(), newArticleCount);
    }

    @Transactional
    public void record(List<FollowedStoryAlertCandidate> candidates, List<PushDelivery> pushDeliveries,
                       PushDeliveryPlan deliveryPlan, List<PushSendOutcome> outcomes, boolean isAllFailed, Instant sentAt) {
        List<Long> notificationIds = pushDeliveries.stream().map(delivery -> delivery.pushContent().notificationId()).toList();
        if (isAllFailed) {
            notificationRepository.deleteAllByIdInBatch(notificationIds);
            pushDeliveryRecorder.deleteUnregisteredDevices(outcomes);
            return;
        }
        candidates.forEach(candidate -> accountFollowedArticleRepository.markStoryAlerted(
                candidate.accountId(), candidate.followedArticleId(), sentAt));
        pushDeliveryRecorder.recordOutcomes(outcomes, deliveryPlan.deviceIdByPushToken(), sentAt);
        pushDeliveryRecorder.holdDeliveries(deliveryPlan.heldDeliveries(), sentAt);
        pushDeliveryRecorder.queueRetries(deliveryPlan, outcomes, sentAt);
        pushDeliveryRecorder.addDeliveryCounts(PushDeliveryRecorder.toPlanTally(deliveryPlan, outcomes));
        if (PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.ACCEPTED) > 0) {
            pushDeliveryRecorder.markPushed(notificationIds, sentAt);
        }
    }
}
