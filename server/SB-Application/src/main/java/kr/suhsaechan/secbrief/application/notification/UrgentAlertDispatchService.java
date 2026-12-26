package kr.suhsaechan.secbrief.application.notification;

import java.time.Duration;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.application.story.StoryAlertDeduplicator;
import kr.suhsaechan.secbrief.application.story.StoryAlertDuplicates;
import kr.suhsaechan.secbrief.member.account.AccountAlertSettings;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSendStatus;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * 알림 유스케이스: 판정 대기 기사 > 공통 기록(긴급) > 기기별 판정(바로·아침 요약·안 알림) > 발송(방해 금지 시간이면 보류) > 기록
 * AI 판단이 끝난 기사만 후보 (60분 지나면 규칙만으로, #97), 같은 사건 묶음은 기기마다 한 번만 (#163), 기사 제목·푸시 토큰은 로그에 남기지 않음
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UrgentAlertDispatchService {

    // 한 틱에 판정하는 기사 수 상한 (넘는 분량은 다음 틱)
    static final int MAXIMUM_ARTICLES_PER_TICK = 200;
    // 알림이 꺼진 동안 남겨 두는 대기 기사의 나이 상한
    private static final Duration MAXIMUM_PAUSED_ALERT_AGE = Duration.ofHours(24);

    private final ArticleRepository articleRepository;
    private final PushDeviceRepository pushDeviceRepository;
    private final PushSender pushSender;
    private final UrgentAlertRecorder urgentAlertRecorder;
    private final TagCatalogProvider tagCatalogProvider;
    private final StoryAlertDeduplicator storyAlertDeduplicator;
    private final AccountAlertSettingsLookup accountAlertSettingsLookup;
    private final DigestBroadening digestBroadening;
    private final Clock clock;

    /**
     * 긴급 알림이 꺼진 틱: 하루 지난 대기 기사는 처리 표시만 (다시 켤 때 옛 소식이 몰려가지 않게)
     */
    public void skipStaleAlerts() {
        Instant now = clock.instant();
        urgentAlertRecorder.markStaleArticlesNotified(now.minus(MAXIMUM_PAUSED_ALERT_AGE), now);
    }

    /**
     * 틱 1회: 후보 조회 > 공통 기록 > 기기별 판정·글 > 발송 > 기록
     * 발송이 전부 실패하면 기록을 취소하고 기사를 대기로 남김 (다음 틱에 다시), 받을 기기가 없거나 알리지 않는 기사도 처리한 것으로 표시
     */
    public UrgentAlertDispatchResult dispatchPendingAlerts() {
        if (!pushSender.isAvailable()) {
            return UrgentAlertDispatchResult.nothingToSend();
        }
        Instant now = clock.instant();
        List<Article> pendingArticles = articleRepository.findAlertCandidates(
                now.minus(Article.AI_JUDGEMENT_HOLD_DURATION), Limit.of(MAXIMUM_ARTICLES_PER_TICK));
        if (pendingArticles.isEmpty()) {
            return UrgentAlertDispatchResult.nothingToSend();
        }
        TagCatalog catalog = tagCatalogProvider.getCatalog();
        List<AlertCandidate> candidates = pendingArticles.stream()
                .map(article -> AlertCandidate.from(article, catalog))
                .toList();
        // 같은 묶음 중복 판정 값 (형제를 이미 알렸으면 빼고 처리 표시만)
        StoryAlertDuplicates storyDuplicates = storyAlertDeduplicator.load(
                pendingArticles.stream().map(Article::getId).toList(), now);

        // 공통 기록 1건 (알릴 만한 긴급 기사 전체, 기기가 없어도 알림함에는 남김)
        List<Article> urgentArticles = storyDuplicates.filterShared(UrgentAlertPolicy.toOrderedArticles(candidates.stream()
                .filter(candidate -> candidate.urgentCategory() != null)
                .map(AlertCandidate::article)
                .toList()), Article::getId);
        Notification sharedNotification = urgentArticles.isEmpty()
                ? null
                : urgentAlertRecorder.saveSharedAlertNotification(urgentArticles, now);

        // 기기별 판정 > 바로 알림 글 + 아침 요약 대기분
        DeviceDispatchPlan dispatchPlan = toDeviceDispatchPlan(candidates, sharedNotification, urgentArticles, storyDuplicates, now);
        PushDeliveryPlan deliveryPlan = PushDeliveryPlan.of(dispatchPlan.pushDeliveries(), now);
        List<Long> notificationIds = new ArrayList<>(dispatchPlan.deviceNotificationIds());
        if (sharedNotification != null) {
            notificationIds.add(sharedNotification.getId());
        }

        List<PushSendOutcome> outcomes = deliveryPlan.pushMessages().isEmpty()
                ? List.of()
                : pushSender.send(deliveryPlan.pushMessages());
        int acceptedCount = PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.ACCEPTED);
        int failedCount = PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.FAILED);
        int unregisteredCount = PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.DEVICE_NOT_REGISTERED);

        // 전부 실패 (제공자 장애 등): 기록 취소, 기사를 대기로 남기고 무효 기기만 정리
        if (acceptedCount == 0 && failedCount > 0) {
            urgentAlertRecorder.cancelDispatch(notificationIds, outcomes);
            log.warn("[urgent alert] failed 502 : all sends failed : articles={}, devices={}",
                    pendingArticles.size(), deliveryPlan.pushMessages().size());
            return new UrgentAlertDispatchResult(pendingArticles.size(), 0, failedCount, unregisteredCount, true);
        }

        urgentAlertRecorder.recordDispatch(pendingArticles.stream().map(Article::getId).toList(), now,
                notificationIds, deliveryPlan, outcomes, dispatchPlan.digestQueueItems());
        log.info("[urgent alert] dispatched : articles={}, accepted={}, failed={}, unregistered={}, held={}, digestQueued={}",
                pendingArticles.size(), acceptedCount, failedCount, unregisteredCount,
                deliveryPlan.heldDeliveries().size(), dispatchPlan.digestQueueItems().size());
        return new UrgentAlertDispatchResult(pendingArticles.size(), acceptedCount, failedCount, unregisteredCount, false);
    }

    // 기기마다: 판정 > 바로 알림 글 (공통 기록에 다 있으면 그 번호, 아니면 기기 전용 기록) + 아침 요약 대기분
    private DeviceDispatchPlan toDeviceDispatchPlan(List<AlertCandidate> candidates, Notification sharedNotification,
                                                    List<Article> sharedArticles, StoryAlertDuplicates storyDuplicates,
                                                    Instant now) {
        Set<Long> sharedArticleIds = sharedNotification == null
                ? Set.of()
                : sharedArticles.stream().map(Article::getId).collect(Collectors.toSet());
        // 공통 기록에 실린 기사 먼저 (같은 묶음이면 기기도 공통 기록의 기사를 고르게, 나머지 순서 유지)
        List<AlertCandidate> orderedCandidates = candidates.stream()
                .sorted(Comparator.comparing((AlertCandidate candidate) -> !sharedArticleIds.contains(candidate.articleId())))
                .toList();
        List<PushDelivery> pushDeliveries = new ArrayList<>();
        List<Long> deviceNotificationIds = new ArrayList<>();
        List<DigestQueueItem> digestQueueItems = new ArrayList<>();
        List<PushDevice> pushDevices = pushDeviceRepository.findAllWithAlertSettings();
        // 계정이 연결된 기기는 계정 관심 기술·받는 방식 (#127)
        Map<Long, AccountAlertSettings> accountSettingsByDeviceId = accountAlertSettingsLookup.findByDeviceId(pushDevices);
        for (PushDevice pushDevice : pushDevices) {
            DeviceAlertSettings settings = DeviceAlertSettings.from(pushDevice, accountSettingsByDeviceId.get(pushDevice.getId()));
            List<AlertedArticle> immediateArticles = new ArrayList<>();
            Set<Long> deviceSelectedStoryIds = new HashSet<>();
            for (AlertCandidate candidate : orderedCandidates) {
                AlertRouteDecision decision = AlertRoutingPolicy.route(candidate, settings,
                        digestBroadening.isEnabled());
                // 알릴 기사만 묶음 중복 확인 (안 알리는 기사가 묶음 자리를 차지하지 않게)
                boolean isRouted = decision.route() == AlertRoute.IMMEDIATE || decision.route() == AlertRoute.DIGEST;
                if (isRouted && storyDuplicates.isDuplicateForDevice(candidate.articleId(), pushDevice.getId(), deviceSelectedStoryIds)) {
                    continue;
                }
                if (decision.route() == AlertRoute.IMMEDIATE) {
                    immediateArticles.add(new AlertedArticle(candidate.article(), decision.alertCategory()));
                } else if (decision.route() == AlertRoute.DIGEST) {
                    digestQueueItems.add(new DigestQueueItem(pushDevice.getId(), candidate.articleId()));
                }
            }
            if (immediateArticles.isEmpty()) {
                continue;
            }
            UrgentAlertContent content = UrgentAlertPolicy.toContent(immediateArticles);
            boolean isCoveredBySharedRecord = sharedNotification != null && immediateArticles.stream()
                    .allMatch(alertedArticle -> sharedArticleIds.contains(alertedArticle.article().getId()));
            Notification notification;
            if (isCoveredBySharedRecord) {
                notification = sharedNotification;
            } else {
                notification = urgentAlertRecorder.saveDeviceAlertNotification(pushDevice.getId(), content,
                        immediateArticles, now);
                deviceNotificationIds.add(notification.getId());
            }
            // 기사 1건 알림만 경보단계 화면으로 열 수 있음 (여러 건은 알림 상세)
            boolean isAlertLevelArticle = content.articleId() != null
                    && UrgentAlertPolicy.isAlertLevelArticle(immediateArticles.get(0).article());
            pushDeliveries.add(new PushDelivery(pushDevice, new PushContent(notification.getId(),
                    notification.getExposedNumber(), NotificationKind.ALERT,
                    content.title(), content.body(), content.articleId(), content.articleCount(), isAlertLevelArticle)));
        }
        return new DeviceDispatchPlan(pushDeliveries, deviceNotificationIds, digestQueueItems);
    }

    private record DeviceDispatchPlan(List<PushDelivery> pushDeliveries, List<Long> deviceNotificationIds,
                                      List<DigestQueueItem> digestQueueItems) {
    }
}
