package kr.suhsaechan.secbrief.application.notification;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.application.account.InactiveAccountPolicy;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.member.push.PushMessage;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSendStatus;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.member.repository.AccountDeletionPushTarget;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 장기 미사용 계정 정리 예정 푸시 (알림 틱마다, #299): 정리 30일 전 구간 계정의 연결 기기마다 1번
 * 방해 금지 시간·발송 실패는 기록하지 않아 다음 틱에 다시, 알림함 기록 없음 (이전 서버가 모르는 알림 종류를 DB 에 남기지 않음)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountDeletionNoticePushService {

    // 한 틱에 보는 기기 수 상한 (넘는 분량은 다음 틱)
    static final int MAXIMUM_DEVICES_PER_TICK = 500;
    static final String TITLE = "계정 정리 예정일이 다가와요";
    private static final DateTimeFormatter DELETION_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy년 M월 d일");

    private final PushDeviceRepository pushDeviceRepository;
    private final PushSender pushSender;
    private final PushDeliveryRecorder pushDeliveryRecorder;
    private final SystemConfigService systemConfigService;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    /**
     * 대상 조회(방해 금지 시간 제외) > 발송 > 결과 기록
     *
     * @return 접수된 푸시 수
     */
    public int sendDeletionNotices() {
        if (!systemConfigService.getBoolean(ConfigKey.INACTIVE_ACCOUNT_PUSH_ENABLED) || !pushSender.isAvailable()) {
            return 0;
        }
        Instant now = clock.instant();
        List<AccountDeletionPushTarget> sendableTargets = findSendableTargets(now);
        if (sendableTargets.isEmpty()) {
            return 0;
        }
        List<PushSendOutcome> outcomes = pushSender.send(sendableTargets.stream()
                .map(AccountDeletionNoticePushService::toPushMessage)
                .toList());
        recordOutcomes(sendableTargets, outcomes, now);
        int acceptedCount = PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.ACCEPTED);
        log.info("[account deletion notice] sent : messages={}, accepted={}", sendableTargets.size(), acceptedCount);
        return acceptedCount;
    }

    // 정리 전 30일 구간(이미 정리 대상인 계정 제외) 중 지금 방해 금지 시간이 아닌 기기
    private List<AccountDeletionPushTarget> findSendableTargets(Instant now) {
        return pushDeviceRepository.findAccountDeletionPushTargets(InactiveAccountPolicy.toDeletionCutoff(now),
                        InactiveAccountPolicy.toDeletionNoticeCutoff(now), Limit.of(MAXIMUM_DEVICES_PER_TICK))
                .stream()
                .filter(target -> !target.pushDevice().getQuietHours().isActiveAt(now))
                .toList();
    }

    // 티켓·무효 기기 반영 > 접수된 기기만 보낸 시각 표시
    private void recordOutcomes(List<AccountDeletionPushTarget> targets, List<PushSendOutcome> outcomes, Instant sentAt) {
        Map<String, Long> deviceIdByPushToken = targets.stream().collect(Collectors.toMap(
                target -> target.pushDevice().getPushToken(), target -> target.pushDevice().getId()));
        List<Long> acceptedDeviceIds = outcomes.stream()
                .filter(outcome -> outcome.status() == PushSendStatus.ACCEPTED)
                .map(outcome -> deviceIdByPushToken.get(outcome.pushToken()))
                .toList();
        transactionTemplate.executeWithoutResult(status -> {
            pushDeliveryRecorder.recordOutcomes(outcomes, deviceIdByPushToken, sentAt);
            if (!acceptedDeviceIds.isEmpty()) {
                pushDeviceRepository.markAccountDeletionPushed(acceptedDeviceIds, sentAt);
            }
        });
    }

    private static PushMessage toPushMessage(AccountDeletionPushTarget target) {
        LocalDate deletionDate = InactiveAccountPolicy.toScheduledDeletionDate(target.accountLastSeenAt());
        return new PushMessage(target.pushDevice().getPushToken(), TITLE,
                DELETION_DATE_FORMAT.format(deletionDate) + " 전에 앱을 열면 계정이 그대로 유지돼요",
                NotificationPushData.forAccountDeletionNotice(), UrgentAlertPolicy.ANDROID_CHANNEL_ID);
    }
}
