package kr.suhsaechan.secbrief.application.notification;

import kr.suhsaechan.secbrief.member.account.AccountAlertLogRepository;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.member.account.AccountFollowedArticleRepository;
import kr.suhsaechan.secbrief.member.account.FollowedStoryAlertCandidate;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSendStatus;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 관심 사안 후속 알림 (알림 틱마다, #240): 새 기사가 들어온 관심 > 계정의 연결 기기마다 FOLLOWED_STORY_UPDATE 1건
 * 사안당 하루(서울) 1번, 같은 사안(사안 기사가 겹치는 관심)을 여러 번 따라가도 1번, 계정마다 틱 1회에 사안 1개(나머지는 다음 틱)
 * 하루 상한에 걸리면 푸시 없이 알림 처리 (AccountAlertDailyQuota, #477)
 * 방해 금지 시간이면 보류, 전부 실패하면 기록을 지우고 다음 틱에 다시
 * 들어온 지 7일이 지난 기사는 새 소식으로 알리지 않음 (AccountAlertBacklogPolicy)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FollowedStoryAlertService {

    // 한 틱에 보는 후보 수 상한 (넘는 분량은 다음 틱)
    static final int MAXIMUM_CANDIDATES_PER_TICK = 500;

    private final AccountFollowedArticleRepository accountFollowedArticleRepository;
    private final PushDeviceRepository pushDeviceRepository;
    private final ArticleRepository articleRepository;
    private final PushSender pushSender;
    private final FollowedStoryAlertRecorder followedStoryAlertRecorder;
    private final AccountAlertLogRepository accountAlertLogRepository;
    private final SystemConfigService systemConfigService;
    private final Clock clock;

    /**
     * @return 접수된 푸시 수
     */
    public int sendFollowedStoryUpdates() {
        if (!systemConfigService.getBoolean(ConfigKey.FOLLOWED_STORY_ALERT_ENABLED) || !pushSender.isAvailable()) {
            return 0;
        }
        Instant now = clock.instant();
        Instant startOfToday = AccountAlertDailyQuota.toAlertDate(now).atStartOfDay(AccountAlertDailyQuota.ALERT_DAY_ZONE).toInstant();
        List<FollowedStoryAlertCandidate> candidates = accountFollowedArticleRepository.findAlertCandidates(
                startOfToday, AccountAlertBacklogPolicy.toOldestAlertableTime(now), MAXIMUM_CANDIDATES_PER_TICK);
        if (candidates.isEmpty()) {
            return 0;
        }
        List<FollowedStoryAlertCandidate> selectedCandidates = new ArrayList<>();
        List<PushDelivery> pushDeliveries = new ArrayList<>();
        // 계정마다 알림 1건씩 따로 기록 (하루 상한이 계정별)
        candidates.stream()
                .collect(Collectors.groupingBy(FollowedStoryAlertCandidate::accountId, LinkedHashMap::new, Collectors.toList()))
                .forEach((accountId, accountCandidates) -> {
                    List<FollowedStoryAlertCandidate> story = selectStoryToPush(accountId, accountCandidates, now);
                    if (!story.isEmpty()) {
                        selectedCandidates.addAll(story);
                        pushDeliveries.addAll(toPushDeliveries(story.getFirst(), now));
                    }
                });
        if (selectedCandidates.isEmpty()) {
            return 0;
        }
        PushDeliveryPlan deliveryPlan = PushDeliveryPlan.of(pushDeliveries, now);
        List<PushSendOutcome> outcomes = deliveryPlan.sendWith(pushSender);
        followedStoryAlertRecorder.record(selectedCandidates, pushDeliveries, deliveryPlan, outcomes, now);
        int acceptedCount = PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.ACCEPTED);
        log.info("[followed story alert] sent : follows={}, messages={}, accepted={}, held={}", selectedCandidates.size(),
                deliveryPlan.pushMessages().size(), acceptedCount, deliveryPlan.heldDeliveries().size());
        return acceptedCount;
    }

    // 계정의 사안마다 상한 판정 > 보낼 첫 사안 1개의 관심들 (나머지 보낼 것은 다음 틱), 상한에 걸린 것은 바로 알림 처리
    private List<FollowedStoryAlertCandidate> selectStoryToPush(long accountId, List<FollowedStoryAlertCandidate> candidates,
                                                                Instant now) {
        AccountAlertDailyQuota quota = new AccountAlertDailyQuota(
                systemConfigService.getInt(ConfigKey.ACCOUNT_ALERT_DAILY_PUSH_LIMIT),
                accountAlertLogRepository.findPushed(accountId, AccountAlertDailyQuota.toAlertDate(now)));
        Map<String, List<FollowedStoryAlertCandidate>> candidatesByStoryKey = candidates.stream()
                .collect(Collectors.groupingBy(FollowedStoryAlertRecorder::toStoryKey, LinkedHashMap::new, Collectors.toList()));
        List<FollowedStoryAlertCandidate> pushedStory = List.of();
        for (Map.Entry<String, List<FollowedStoryAlertCandidate>> story : candidatesByStoryKey.entrySet()) {
            AccountAlertDailyQuota.Decision decision = quota.decide(NotificationKind.FOLLOWED_STORY_UPDATE.name(),
                    story.getKey(), false);
            if (decision != AccountAlertDailyQuota.Decision.PUSH) {
                recordWithoutPush(accountId, story.getValue(), decision == AccountAlertDailyQuota.Decision.OVERFLOW, now);
            } else if (pushedStory.isEmpty()) {
                pushedStory = story.getValue();
            }
        }
        return pushedStory;
    }

    private void recordWithoutPush(long accountId, List<FollowedStoryAlertCandidate> story, boolean isOverflow, Instant now) {
        articleRepository.findById(story.getFirst().latestArticleId()).ifPresent(latestArticle ->
                followedStoryAlertRecorder.recordWithoutPush(story, latestArticle,
                        pushDeviceRepository.findAllByAccountId(accountId).stream().map(PushDevice::getId).toList(),
                        isOverflow, now));
    }

    // 사안 1개 > 계정의 연결 기기마다 기록 + 글
    private List<PushDelivery> toPushDeliveries(FollowedStoryAlertCandidate candidate, Instant now) {
        List<PushDelivery> pushDeliveries = new ArrayList<>();
        articleRepository.findById(candidate.latestArticleId()).ifPresent(latestArticle -> {
            for (PushDevice pushDevice : pushDeviceRepository.findAllByAccountId(candidate.accountId())) {
                pushDeliveries.add(new PushDelivery(pushDevice, followedStoryAlertRecorder.saveNotification(
                        pushDevice.getId(), latestArticle, candidate.newArticleCount(), now)));
            }
        });
        return pushDeliveries;
    }
}
