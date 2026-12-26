package kr.suhsaechan.secbrief.application.notification;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.change.ArticleChange;
import kr.suhsaechan.secbrief.member.account.AccountCveSubscriptionRepository;
import kr.suhsaechan.secbrief.member.account.CveChangeAlertCandidate;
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
 * CVE 변경 알림 기록: 기기 전용 CVE_CHANGE 기록 저장, 발송 결과 반영(전부 실패: 기록 취소, 그 밖: 알린 변경 번호 표시)
 */
@Component
@RequiredArgsConstructor
public class CveChangeAlertRecorder {

    private final NotificationRepository notificationRepository;
    private final AccountCveSubscriptionRepository accountCveSubscriptionRepository;
    private final PushDeliveryRecorder pushDeliveryRecorder;

    /** 기록 저장 > 그 기록의 푸시 글: 그 CVE 기사 1건으로 열림 */
    @Transactional
    public PushContent saveNotification(long pushDeviceId, CveChangeAlertCandidate candidate, List<ArticleChange> changes,
                                        Instant createdAt) {
        String body = CveChangeAlertMessagePolicy.toBody(candidate.cveId(), changes);
        Notification notification = NotificationRepository.saveForDevice(notificationRepository, Notification.createForDevice(
                NotificationKind.CVE_CHANGE, pushDeviceId, AlertCategory.INTEREST, CveChangeAlertMessagePolicy.TITLE, body,
                List.of(new NotificationArticle(0, candidate.articleId(), AlertCategory.INTEREST)), createdAt));
        return new PushContent(notification.getId(), notification.getExposedNumber(), NotificationKind.CVE_CHANGE, CveChangeAlertMessagePolicy.TITLE, body,
                candidate.articleId(), changes.size());
    }

    @Transactional
    public void record(List<CveChangeAlertCandidate> candidates, List<PushDelivery> pushDeliveries,
                       PushDeliveryPlan deliveryPlan, List<PushSendOutcome> outcomes, boolean isAllFailed, Instant sentAt) {
        List<Long> notificationIds = pushDeliveries.stream().map(delivery -> delivery.pushContent().notificationId()).toList();
        if (isAllFailed) {
            notificationRepository.deleteAllByIdInBatch(notificationIds);
            pushDeliveryRecorder.deleteUnregisteredDevices(outcomes);
            return;
        }
        candidates.forEach(candidate -> accountCveSubscriptionRepository.markAlerted(
                candidate.accountId(), candidate.cveId(), candidate.latestChangeId()));
        pushDeliveryRecorder.recordOutcomes(outcomes, deliveryPlan.deviceIdByPushToken(), sentAt);
        pushDeliveryRecorder.holdDeliveries(deliveryPlan.heldDeliveries(), sentAt);
        pushDeliveryRecorder.queueRetries(deliveryPlan, outcomes, sentAt);
        pushDeliveryRecorder.addDeliveryCounts(PushDeliveryRecorder.toPlanTally(deliveryPlan, outcomes));
        if (PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.ACCEPTED) > 0) {
            pushDeliveryRecorder.markPushed(notificationIds, sentAt);
        }
    }
}
