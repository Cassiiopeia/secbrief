package kr.suhsaechan.secbrief.application.notification;

import kr.suhsaechan.secbrief.member.account.AccountAlertLogRepository;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Comparator;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.change.ArticleChange;
import kr.suhsaechan.secbrief.advisory.change.ArticleChangeKind;
import kr.suhsaechan.secbrief.advisory.change.ArticleChangeRepository;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.member.account.AccountCveSubscriptionRepository;
import kr.suhsaechan.secbrief.member.account.CveChangeAlertCandidate;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.member.push.PushSendStatus;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 구독 CVE 변경 알림 (알림 틱마다, #327): 새 변경(article_change, #153)이 생긴 구독 > 계정의 연결 기기마다 CVE_CHANGE 1건
 * 감지한 지 7일이 지난 변화는 알리지 않음 (AccountAlertBacklogPolicy)
 * 계정마다 틱 1회에 CVE 1개 푸시 (나머지는 다음 틱), 방해 금지 시간이면 보류, 전부 실패하면 기록을 지우고 다음 틱에 다시
 * 하루 상한·같은 CVE 1통에 걸리면 푸시 없이 알림 처리 (AccountAlertDailyQuota, #477)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CveChangeAlertService {

    // 한 틱에 보는 후보 수 상한 (넘는 분량은 다음 틱)
    static final int MAXIMUM_CANDIDATES_PER_TICK = 500;

    private final AccountCveSubscriptionRepository accountCveSubscriptionRepository;
    private final ArticleChangeRepository articleChangeRepository;
    private final PushDeviceRepository pushDeviceRepository;
    private final PushSender pushSender;
    private final CveChangeAlertRecorder cveChangeAlertRecorder;
    private final AccountAlertLogRepository accountAlertLogRepository;
    private final SystemConfigService systemConfigService;
    private final Clock clock;

    /**
     * @return 접수된 푸시 수
     */
    public int sendCveChangeAlerts() {
        if (!systemConfigService.getBoolean(ConfigKey.CVE_CHANGE_ALERT_ENABLED) || !pushSender.isAvailable()) {
            return 0;
        }
        Instant now = clock.instant();
        Instant oldestAlertableTime = AccountAlertBacklogPolicy.toOldestAlertableTime(now);
        List<CveChangeAlertCandidate> candidates =
                accountCveSubscriptionRepository.findAlertCandidates(oldestAlertableTime, MAXIMUM_CANDIDATES_PER_TICK);
        if (candidates.isEmpty()) {
            return 0;
        }
        List<CveChangeAlert> pushedAlerts = selectAlertsToPush(candidates, now);
        if (pushedAlerts.isEmpty()) {
            return 0;
        }
        List<PushDelivery> pushDeliveries = toPushDeliveries(pushedAlerts, now);
        PushDeliveryPlan deliveryPlan = PushDeliveryPlan.of(pushDeliveries, now);
        List<PushSendOutcome> outcomes = deliveryPlan.sendWith(pushSender);
        cveChangeAlertRecorder.record(pushedAlerts, pushDeliveries, deliveryPlan, outcomes, now);
        int acceptedCount = PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.ACCEPTED);
        log.info("[cve change alert] sent : subscriptions={}, messages={}, accepted={}, held={}", pushedAlerts.size(),
                deliveryPlan.pushMessages().size(), acceptedCount, deliveryPlan.heldDeliveries().size());
        return acceptedCount;
    }

    // 계정마다: 악용 확인 먼저 > 상한 판정 > 보낼 것 1개만 고름 (발송 결과를 푸시 토큰으로 맞추므로 한 번에 기기당 1건)
    // 안 보낼 것(상한, 오늘 이미 알린 CVE)은 바로 알림 처리, 남은 보낼 것은 다음 틱
    private List<CveChangeAlert> selectAlertsToPush(List<CveChangeAlertCandidate> candidates, Instant now) {
        Instant oldestAlertableTime = AccountAlertBacklogPolicy.toOldestAlertableTime(now);
        Map<Long, List<CveChangeAlert>> alertsByAccountId = candidates.stream()
                .map(candidate -> new CveChangeAlert(candidate, findAlertedChanges(candidate, oldestAlertableTime)))
                .collect(Collectors.groupingBy(alert -> alert.candidate().accountId(), LinkedHashMap::new, Collectors.toList()));
        int dailyLimit = systemConfigService.getInt(ConfigKey.ACCOUNT_ALERT_DAILY_PUSH_LIMIT);
        List<CveChangeAlert> pushedAlerts = new ArrayList<>();
        alertsByAccountId.forEach((accountId, alerts) -> {
            AccountAlertDailyQuota quota = new AccountAlertDailyQuota(dailyLimit,
                    accountAlertLogRepository.findPushed(accountId, AccountAlertDailyQuota.toAlertDate(now)));
            List<Long> pushDeviceIds = pushDeviceRepository.findAllByAccountId(accountId).stream().map(PushDevice::getId).toList();
            boolean isPushSelected = false;
            for (CveChangeAlert alert : alerts.stream()
                    .sorted(Comparator.comparing((CveChangeAlert alert) -> !alert.isExploitConfirmed())).toList()) {
                AccountAlertDailyQuota.Decision decision = quota.decide(NotificationKind.CVE_CHANGE.name(),
                        alert.candidate().cveId(), alert.isExploitConfirmed());
                if (decision != AccountAlertDailyQuota.Decision.PUSH) {
                    cveChangeAlertRecorder.recordWithoutPush(alert, pushDeviceIds,
                            decision == AccountAlertDailyQuota.Decision.OVERFLOW, now);
                } else if (!isPushSelected) {
                    pushedAlerts.add(alert);
                    isPushSelected = true;
                }
            }
        });
        return pushedAlerts;
    }

    // 계정(CVE) > 연결 기기마다 기록 + 글
    private List<PushDelivery> toPushDeliveries(List<CveChangeAlert> alerts, Instant now) {
        List<PushDelivery> pushDeliveries = new ArrayList<>();
        for (CveChangeAlert alert : alerts) {
            for (PushDevice pushDevice : pushDeviceRepository.findAllByAccountId(alert.candidate().accountId())) {
                pushDeliveries.add(new PushDelivery(pushDevice, cveChangeAlertRecorder.saveNotification(
                        pushDevice.getId(), alert.candidate(), alert.changes(), now)));
            }
        }
        return pushDeliveries;
    }

    // 마지막으로 알린 번호 뒤 ~ 이번에 알릴 가장 큰 번호의 변경 (알림에서 빼는 종류, 기한 지난 변화 제외)
    private List<ArticleChange> findAlertedChanges(CveChangeAlertCandidate candidate, Instant oldestAlertableTime) {
        return articleChangeRepository
                .findByArticleIdAndIsBackfillFalseAndIdGreaterThanOrderByIdAsc(candidate.articleId(), candidate.alertedChangeId())
                .stream()
                .filter(change -> change.getId() <= candidate.latestChangeId())
                .filter(change -> !change.getDetectedAt().isBefore(oldestAlertableTime))
                .filter(change -> change.getChangeKind() != ArticleChangeKind.BRIEF_REWRITTEN)
                .collect(Collectors.toList());
    }
}
