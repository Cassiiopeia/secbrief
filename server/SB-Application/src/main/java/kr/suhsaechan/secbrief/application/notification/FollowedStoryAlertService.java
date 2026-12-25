package kr.suhsaechan.secbrief.application.notification;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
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
 * 방해 금지 시간이면 보류, 전부 실패하면 기록을 지우고 다음 틱에 다시
 * 들어온 지 7일이 지난 기사는 새 소식으로 알리지 않음 (AccountAlertBacklogPolicy)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FollowedStoryAlertService {

    // 한 틱에 보는 후보 수 상한 (넘는 분량은 다음 틱)
    static final int MAXIMUM_CANDIDATES_PER_TICK = 500;
    private static final ZoneId ALERT_DAY_ZONE = ZoneId.of("Asia/Seoul");

    private final AccountFollowedArticleRepository accountFollowedArticleRepository;
    private final PushDeviceRepository pushDeviceRepository;
    private final ArticleRepository articleRepository;
    private final PushSender pushSender;
    private final FollowedStoryAlertRecorder followedStoryAlertRecorder;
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
        Instant startOfToday = LocalDate.ofInstant(now, ALERT_DAY_ZONE).atStartOfDay(ALERT_DAY_ZONE).toInstant();
        List<FollowedStoryAlertCandidate> candidates = accountFollowedArticleRepository.findAlertCandidates(
                startOfToday, AccountAlertBacklogPolicy.toOldestAlertableTime(now), MAXIMUM_CANDIDATES_PER_TICK);
        if (candidates.isEmpty()) {
            return 0;
        }
        List<FollowedStoryAlertCandidate> selectedCandidates = selectOneStoryPerAccount(candidates);
        List<PushDelivery> pushDeliveries = toPushDeliveries(selectedCandidates, now);
        PushDeliveryPlan deliveryPlan = PushDeliveryPlan.of(pushDeliveries, now);
        List<PushSendOutcome> outcomes = deliveryPlan.pushMessages().isEmpty()
                ? List.of()
                : pushSender.send(deliveryPlan.pushMessages());
        int acceptedCount = PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.ACCEPTED);
        boolean isAllFailed = acceptedCount == 0
                && PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.FAILED) > 0;
        followedStoryAlertRecorder.record(selectedCandidates, pushDeliveries, deliveryPlan, outcomes, isAllFailed, now);
        log.info("[followed story alert] sent : follows={}, messages={}, accepted={}, held={}", selectedCandidates.size(),
                deliveryPlan.pushMessages().size(), acceptedCount, deliveryPlan.heldDeliveries().size());
        return acceptedCount;
    }

    // 계정마다 첫 사안 1개 (발송 결과를 푸시 토큰으로 맞추므로 한 번에 기기당 1건), 같은 사안의 다른 관심도 함께 알림 처리
    private static List<FollowedStoryAlertCandidate> selectOneStoryPerAccount(List<FollowedStoryAlertCandidate> candidates) {
        Map<Long, String> storyKeyByAccountId = new HashMap<>();
        return candidates.stream()
                .filter(candidate -> storyKeyByAccountId.computeIfAbsent(candidate.accountId(), accountId -> toStoryKey(candidate))
                        .equals(toStoryKey(candidate)))
                .toList();
    }

    // 계정(사안) > 연결 기기마다 기록 + 글
    private List<PushDelivery> toPushDeliveries(List<FollowedStoryAlertCandidate> candidates, Instant now) {
        Map<Long, FollowedStoryAlertCandidate> candidateByAccountId = new LinkedHashMap<>();
        candidates.forEach(candidate -> candidateByAccountId.putIfAbsent(candidate.accountId(), candidate));
        Map<Long, Article> articleById = articleRepository
                .findAllById(candidateByAccountId.values().stream().map(FollowedStoryAlertCandidate::latestArticleId).distinct().toList())
                .stream().collect(Collectors.toMap(Article::getId, Function.identity()));
        List<PushDelivery> pushDeliveries = new ArrayList<>();
        for (FollowedStoryAlertCandidate candidate : candidateByAccountId.values()) {
            Article latestArticle = articleById.get(candidate.latestArticleId());
            if (latestArticle == null) {
                continue;
            }
            for (PushDevice pushDevice : pushDeviceRepository.findAllByAccountId(candidate.accountId())) {
                pushDeliveries.add(new PushDelivery(pushDevice, followedStoryAlertRecorder.saveNotification(
                        pushDevice.getId(), latestArticle, candidate.newArticleCount(), now)));
            }
        }
        return pushDeliveries;
    }

    private static String toStoryKey(FollowedStoryAlertCandidate candidate) {
        return candidate.storyId() == null ? "article:" + candidate.followedArticleId() : "story:" + candidate.storyId();
    }
}
