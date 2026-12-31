package kr.suhsaechan.secbrief.application.notification;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.change.ArticleChange;
import kr.suhsaechan.secbrief.member.account.AccountAlertLogRepository;
import kr.suhsaechan.secbrief.member.account.AccountCveSubscriptionRepository;
import kr.suhsaechan.secbrief.member.account.CveChangeAlertCandidate;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.entity.NotificationArticle;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * CVE 변경 알림 기록: 기기 전용 CVE_CHANGE 기록 저장, 발송 결과 반영(전부 실패: 기록 취소, 그 밖: 알린 변경 번호 표시), 푸시 없는 처리
 */
@Component
@RequiredArgsConstructor
public class CveChangeAlertRecorder {

    private final NotificationRepository notificationRepository;
    private final AccountCveSubscriptionRepository accountCveSubscriptionRepository;
    private final PushDeliveryRecorder pushDeliveryRecorder;
    private final AccountAlertLogRepository accountAlertLogRepository;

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

    /** 푸시한 알림 기록: 발송 결과 반영 > 알린 변경 번호 표시 > 오늘 보낸 것에 더함 */
    @Transactional
    public void record(List<CveChangeAlert> alerts, List<PushDelivery> pushDeliveries, PushDeliveryPlan deliveryPlan,
                       List<PushSendOutcome> outcomes, Instant sentAt) {
        if (!pushDeliveryRecorder.recordAccountDelivery(pushDeliveries, deliveryPlan, outcomes, sentAt)) {
            return;
        }
        alerts.forEach(alert -> {
            markAlerted(alert.candidate());
            accountAlertLogRepository.add(alert.toLog(), AccountAlertDailyQuota.toAlertDate(sentAt), true, sentAt);
        });
    }

    /** 푸시 없이 알림 처리: 알림함 기록만 저장, 상한에 걸린 것은 다음 날 묶음 대상으로 남김 */
    @Transactional
    public void recordWithoutPush(CveChangeAlert alert, List<Long> pushDeviceIds, boolean isOverflow, Instant now) {
        pushDeviceIds.forEach(pushDeviceId -> saveNotification(pushDeviceId, alert.candidate(), alert.changes(), now));
        markAlerted(alert.candidate());
        if (isOverflow) {
            accountAlertLogRepository.add(alert.toLog(), AccountAlertDailyQuota.toAlertDate(now), false, now);
        }
    }

    private void markAlerted(CveChangeAlertCandidate candidate) {
        accountCveSubscriptionRepository.markAlerted(candidate.accountId(), candidate.cveId(), candidate.latestChangeId());
    }
}
