package kr.suhsaechan.secbrief.application.notification;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.member.account.AccountAlertLog;
import kr.suhsaechan.secbrief.member.account.AccountAlertLogRepository;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSendStatus;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 하루 상한에 걸린 계정 알림의 다음 날 묶음 (#477, 알림 틱마다): 서울 09시 뒤 전날 넘친 것 > 계정당 1통
 * 그 1통도 그날 상한에 셈, 하루 1번, 전부 실패하면 다음 틱에 다시. 이틀 지난 것은 보내지 않음
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountAlertOverflowDigestService {

    static final LocalTime SEND_FROM_TIME = LocalTime.of(9, 0);
    // 알림 기록 보관 일수
    static final int LOG_RETENTION_DAYS = 30;

    private final AccountAlertLogRepository accountAlertLogRepository;
    private final PushDeviceRepository pushDeviceRepository;
    private final PushSender pushSender;
    private final AccountAlertOverflowDigestRecorder accountAlertOverflowDigestRecorder;
    private final SystemConfigService systemConfigService;
    private final Clock clock;

    /**
     * @return 접수된 푸시 수
     */
    public int sendOverflowDigests() {
        Instant now = clock.instant();
        LocalDate today = AccountAlertDailyQuota.toAlertDate(now);
        boolean isBeforeSendTime = now.atZone(AccountAlertDailyQuota.ALERT_DAY_ZONE).toLocalTime().isBefore(SEND_FROM_TIME);
        List<String> enabledKinds = findEnabledKinds();
        if (isBeforeSendTime || enabledKinds.isEmpty() || !pushSender.isAvailable()) {
            return 0;
        }
        Map<Long, List<AccountAlertLog>> overflowsByAccountId = accountAlertLogRepository
                .findUndigested(today.minusDays(1), enabledKinds).stream()
                .collect(Collectors.groupingBy(AccountAlertLog::accountId, LinkedHashMap::new, Collectors.toList()));
        int acceptedCount = 0;
        for (Map.Entry<Long, List<AccountAlertLog>> account : overflowsByAccountId.entrySet()) {
            acceptedCount += sendDigest(account.getKey(), account.getValue(), today, now);
        }
        accountAlertLogRepository.deleteBefore(today.minusDays(LOG_RETENTION_DAYS));
        return acceptedCount;
    }

    private List<String> findEnabledKinds() {
        List<String> enabledKinds = new ArrayList<>();
        if (systemConfigService.getBoolean(ConfigKey.CVE_CHANGE_ALERT_ENABLED)) {
            enabledKinds.add(NotificationKind.CVE_CHANGE.name());
        }
        if (systemConfigService.getBoolean(ConfigKey.FOLLOWED_STORY_ALERT_ENABLED)) {
            enabledKinds.add(NotificationKind.FOLLOWED_STORY_UPDATE.name());
        }
        return enabledKinds;
    }

    // 오늘 이미 묶음을 보냈거나 상한이 찼으면 건너뜀 (overflows 는 악용 확인 먼저, 최근 순)
    private int sendDigest(long accountId, List<AccountAlertLog> overflows, LocalDate today, Instant now) {
        AccountAlertDailyQuota quota = new AccountAlertDailyQuota(
                systemConfigService.getInt(ConfigKey.ACCOUNT_ALERT_DAILY_PUSH_LIMIT),
                accountAlertLogRepository.findPushed(accountId, today));
        AccountAlertLog leadLog = overflows.stream().filter(log -> log.articleId() != null).findFirst().orElse(null);
        if (quota.hasOverflowDigest() || !quota.hasRoom() || leadLog == null) {
            return 0;
        }
        List<PushDelivery> pushDeliveries = new ArrayList<>();
        for (PushDevice pushDevice : pushDeviceRepository.findAllByAccountId(accountId)) {
            pushDeliveries.add(new PushDelivery(pushDevice,
                    accountAlertOverflowDigestRecorder.saveNotification(pushDevice.getId(), leadLog, overflows, now)));
        }
        PushDeliveryPlan deliveryPlan = PushDeliveryPlan.of(pushDeliveries, now);
        List<PushSendOutcome> outcomes = deliveryPlan.sendWith(pushSender);
        accountAlertOverflowDigestRecorder.record(leadLog, pushDeliveries, deliveryPlan, outcomes, now);
        int acceptedCount = PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.ACCEPTED);
        log.info("[account alert digest] sent : overflows={}, messages={}, accepted={}, held={}", overflows.size(),
                deliveryPlan.pushMessages().size(), acceptedCount, deliveryPlan.heldDeliveries().size());
        return acceptedCount;
    }
}
