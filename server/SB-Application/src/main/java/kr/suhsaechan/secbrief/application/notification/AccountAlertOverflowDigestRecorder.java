package kr.suhsaechan.secbrief.application.notification;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.member.account.AccountAlertLog;
import kr.suhsaechan.secbrief.member.account.AccountAlertLogRepository;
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
 * 넘친 알림 묶음 기록 (#477): 기기 전용 기록 저장 > 발송 결과 반영 > 넘친 것 처리 표시 + 오늘 보낸 것에 더함
 * 앱 변경 없이 열리게 종류는 CVE_CHANGE(CVE 있음)·FOLLOWED_STORY_UPDATE, 여는 곳은 가장 중요한 글
 */
@Component
@RequiredArgsConstructor
public class AccountAlertOverflowDigestRecorder {

    private final NotificationRepository notificationRepository;
    private final AccountAlertLogRepository accountAlertLogRepository;
    private final PushDeliveryRecorder pushDeliveryRecorder;

    @Transactional
    public PushContent saveNotification(long pushDeviceId, AccountAlertLog leadLog, List<AccountAlertLog> overflows,
                                        Instant createdAt) {
        NotificationKind kind = AccountAlertOverflowDigestMessagePolicy.toKind(overflows);
        String title = AccountAlertOverflowDigestMessagePolicy.toTitle(overflows);
        String body = AccountAlertOverflowDigestMessagePolicy.toBody(overflows);
        Notification notification = NotificationRepository.saveForDevice(notificationRepository, Notification.createForDevice(
                kind, pushDeviceId, AlertCategory.INTEREST, title, body,
                List.of(new NotificationArticle(0, leadLog.articleId(), AlertCategory.INTEREST)), createdAt));
        return new PushContent(notification.getId(), notification.getExposedNumber(), kind, title, body,
                leadLog.articleId(), overflows.size());
    }

    @Transactional
    public void record(AccountAlertLog leadLog, List<PushDelivery> pushDeliveries, PushDeliveryPlan deliveryPlan,
                       List<PushSendOutcome> outcomes, Instant sentAt) {
        if (!pushDeliveryRecorder.recordAccountDelivery(pushDeliveries, deliveryPlan, outcomes, sentAt)) {
            return;
        }
        accountAlertLogRepository.markDigested(leadLog.accountId(),
                AccountAlertDailyQuota.toAlertDate(sentAt).minusDays(1), sentAt);
        accountAlertLogRepository.add(new AccountAlertLog(leadLog.accountId(), AccountAlertDailyQuota.OVERFLOW_DIGEST_KIND,
                        AccountAlertDailyQuota.OVERFLOW_DIGEST_KIND, leadLog.articleId(), false),
                AccountAlertDailyQuota.toAlertDate(sentAt), true, sentAt);
    }
}
