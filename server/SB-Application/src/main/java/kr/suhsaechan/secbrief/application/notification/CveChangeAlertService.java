package kr.suhsaechan.secbrief.application.notification;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
 * 계정마다 틱 1회에 CVE 1개 (나머지는 다음 틱), 방해 금지 시간이면 보류, 전부 실패하면 기록을 지우고 다음 틱에 다시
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
        List<CveChangeAlertCandidate> selectedCandidates = selectOneCvePerAccount(candidates);
        List<PushDelivery> pushDeliveries = toPushDeliveries(selectedCandidates, now);
        PushDeliveryPlan deliveryPlan = PushDeliveryPlan.of(pushDeliveries, now);
        List<PushSendOutcome> outcomes = deliveryPlan.pushMessages().isEmpty()
                ? List.of()
                : pushSender.send(deliveryPlan.pushMessages());
        int acceptedCount = PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.ACCEPTED);
        boolean isAllFailed = acceptedCount == 0
                && PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.FAILED) > 0;
        cveChangeAlertRecorder.record(selectedCandidates, pushDeliveries, deliveryPlan, outcomes, isAllFailed, now);
        log.info("[cve change alert] sent : subscriptions={}, messages={}, accepted={}, held={}", selectedCandidates.size(),
                deliveryPlan.pushMessages().size(), acceptedCount, deliveryPlan.heldDeliveries().size());
        return acceptedCount;
    }

    // 계정마다 첫 CVE 1개 (발송 결과를 푸시 토큰으로 맞추므로 한 번에 기기당 1건)
    private static List<CveChangeAlertCandidate> selectOneCvePerAccount(List<CveChangeAlertCandidate> candidates) {
        Set<Long> accountIds = new HashSet<>();
        return candidates.stream().filter(candidate -> accountIds.add(candidate.accountId())).toList();
    }

    // 계정(CVE) > 연결 기기마다 기록 + 글
    private List<PushDelivery> toPushDeliveries(List<CveChangeAlertCandidate> candidates, Instant now) {
        List<PushDelivery> pushDeliveries = new ArrayList<>();
        for (CveChangeAlertCandidate candidate : candidates) {
            List<ArticleChange> changes = findAlertedChanges(candidate, AccountAlertBacklogPolicy.toOldestAlertableTime(now));
            for (PushDevice pushDevice : pushDeviceRepository.findAllByAccountId(candidate.accountId())) {
                pushDeliveries.add(new PushDelivery(pushDevice,
                        cveChangeAlertRecorder.saveNotification(pushDevice.getId(), candidate, changes, now)));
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
