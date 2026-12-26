package kr.suhsaechan.secbrief.application.notification;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.member.account.AccountAlertSettings;
import kr.suhsaechan.secbrief.member.constant.AlertDeliveryMode;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;
import kr.suhsaechan.secbrief.member.entity.DigestItem;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.push.PushMessage;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSendStatus;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.member.repository.DigestItemRepository;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 아침 요약 보내기 (알림 틱마다): 오래된 대기분 버림 > 지금 보낼 회차가 있는 기기만 > 회차 시각까지 쌓인 대기분 > 기기 전용 DIGEST 기록 > 발송 > 기록
 * 넓히기 켬 (#410): 담을 글이 없는 제품 관심 기기는 대신 글 1건 (ProductDigestFallback)
 * 접수되면 대기분 삭제·회차 보냄 표시, 실패하면 기록을 지우고 대기분을 남겨 다음 틱에 다시
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MorningDigestService {

    private final DigestItemRepository digestItemRepository;
    private final PushDeviceRepository pushDeviceRepository;
    private final ArticleRepository articleRepository;
    private final PushSender pushSender;
    private final MorningDigestRecorder morningDigestRecorder;
    private final TagCatalogProvider tagCatalogProvider;
    private final AccountAlertSettingsLookup accountAlertSettingsLookup;
    private final DigestBroadening digestBroadening;
    private final ProductDigestFallback productDigestFallback;
    private final QueuedAlertRelevance queuedAlertRelevance;
    private final Clock clock;

    /**
     * @return 아침 요약을 보낸 기기 수 (접수 기준)
     */
    public int sendDueDigests() {
        if (!pushSender.isAvailable()) {
            return 0;
        }
        Instant now = clock.instant();
        morningDigestRecorder.deleteExpiredItems(now.minus(MorningDigestPolicy.QUEUE_RETENTION_DURATION));
        Map<Long, List<DigestItem>> itemsByDeviceId = queuedAlertRelevance.removeUnwantedDigestItems(
                digestItemRepository.findAllInQueueOrder().stream()
                        .collect(Collectors.groupingBy(item -> item.getId().getPushDeviceId(), LinkedHashMap::new,
                                Collectors.toList())));
        boolean isBroadened = digestBroadening.isEnabled();
        if (itemsByDeviceId.isEmpty() && !isBroadened) {
            return 0;
        }
        // 넓히기면 대기분 없는 기기도 봄 (관심 기술까지 읽은 조회)
        List<PushDevice> queuedDevices = isBroadened
                ? pushDeviceRepository.findAllWithAlertSettings()
                : pushDeviceRepository.findAllById(itemsByDeviceId.keySet());
        // 계정이 연결된 기기는 계정 요약 시각 (#127)
        Map<Long, AccountAlertSettings> accountSettingsByDeviceId = accountAlertSettingsLookup.findByDeviceId(queuedDevices);
        // 보낼 기기: 회차 날짜 + 그 회차에 담을 글 (회차 시각 뒤에 들어온 글은 다음 회차)
        Map<PushDevice, LocalDate> deliveryDateByDevice = new LinkedHashMap<>();
        Map<Long, List<Long>> articleIdsByDeviceId = new HashMap<>();
        Map<PushDevice, LocalDate> fallbackDateByDevice = new LinkedHashMap<>();
        Map<Long, AlertInterests> fallbackInterestsByDeviceId = new LinkedHashMap<>();
        Map<Long, Set<Long>> queuedIdsByDeviceId = new HashMap<>();
        Map<Long, Instant> fallbackSendableAtByDeviceId = new HashMap<>();
        // 상한에서 먼저 담을 관심 제품 (넓히기만)
        Map<Long, Set<String>> productCodesByDeviceId = new HashMap<>();
        // 실행 기록용: 지금 회차인 기기, 그중 관심 기술을 고른 기기, 대기 글 수
        DueCounts dueCounts = new DueCounts();
        for (PushDevice pushDevice : queuedDevices) {
            LocalTime digestTime = Optional.ofNullable(accountSettingsByDeviceId.get(pushDevice.getId()))
                    .map(AccountAlertSettings::digestTime).orElse(pushDevice.getDigestTime());
            pushDevice.findDueDigest(now, digestTime).ifPresent(delivery -> {
                List<DigestItem> queuedItems = itemsByDeviceId.getOrDefault(pushDevice.getId(), List.of());
                List<Long> articleIds = queuedItems.stream()
                        .filter(item -> !item.getQueuedAt().isAfter(delivery.sendableAt()))
                        .map(item -> item.getId().getArticleId())
                        .toList();
                DeviceAlertSettings settings = DeviceAlertSettings.from(pushDevice,
                        accountSettingsByDeviceId.get(pushDevice.getId()));
                dueCounts.add(delivery.sendableAt(), !settings.interests().isEmpty(), articleIds.size());
                if (isBroadened) {
                    productCodesByDeviceId.put(pushDevice.getId(), settings.interests().productCodes());
                }
                if (!articleIds.isEmpty()) {
                    deliveryDateByDevice.put(pushDevice, delivery.date());
                    articleIdsByDeviceId.put(pushDevice.getId(), articleIds);
                } else if (isBroadened) {
                    if (settings.deliveryMode() == AlertDeliveryMode.DIGEST
                            && !settings.interests().productCodes().isEmpty()) {
                        fallbackDateByDevice.put(pushDevice, delivery.date());
                        fallbackInterestsByDeviceId.put(pushDevice.getId(), settings.interests());
                        fallbackSendableAtByDeviceId.put(pushDevice.getId(), delivery.sendableAt());
                        queuedIdsByDeviceId.put(pushDevice.getId(), queuedItems.stream()
                                .map(item -> item.getId().getArticleId()).collect(Collectors.toSet()));
                    }
                }
            });
        }
        TagCatalog catalog = tagCatalogProvider.getCatalog();
        ProductDigestFallback.Picks fallbackPicks = productDigestFallback.findByDeviceId(fallbackInterestsByDeviceId,
                queuedIdsByDeviceId, fallbackSendableAtByDeviceId, catalog, now);
        Map<Long, Article> fallbackByDeviceId = fallbackPicks.articleByDeviceId();
        fallbackDateByDevice.forEach((pushDevice, date) -> {
            Article fallbackArticle = fallbackByDeviceId.get(pushDevice.getId());
            if (fallbackArticle != null) {
                deliveryDateByDevice.put(pushDevice, date);
                articleIdsByDeviceId.put(pushDevice.getId(), List.of(fallbackArticle.getId()));
            }
        });
        if (deliveryDateByDevice.isEmpty()) {
            logRun(dueCounts, fallbackPicks, 0, 0, 0);
            return 0;
        }
        Map<Long, Article> articleById = articleRepository.findAllById(articleIdsByDeviceId.values().stream()
                        .flatMap(List::stream).distinct().toList()).stream()
                .collect(Collectors.toMap(Article::getId, Function.identity()));

        // 기기마다 기록 1건 + 메시지 1건
        List<PushMessage> pushMessages = new ArrayList<>();
        Map<String, DigestDelivery> deliveryByPushToken = new HashMap<>();
        for (PushDevice pushDevice : deliveryDateByDevice.keySet()) {
            List<Article> articles = articleIdsByDeviceId.get(pushDevice.getId()).stream()
                    .map(articleById::get).filter(Objects::nonNull).toList();
            if (articles.isEmpty()) {
                continue;
            }
            List<Article> includedArticles = isBroadened
                    ? MorningDigestPolicy.toCappedArticles(articles,
                            productCodesByDeviceId.getOrDefault(pushDevice.getId(), Set.of()))
                    : articles;
            UrgentAlertContent content = fallbackByDeviceId.containsKey(pushDevice.getId())
                    ? MorningDigestPolicy.toFallbackContent(articles.get(0), catalog)
                    : MorningDigestPolicy.toContent(includedArticles, catalog, articles.size() - includedArticles.size());
            Notification notification = morningDigestRecorder.saveDigestNotification(pushDevice.getId(), content,
                    includedArticles, now);
            long notificationId = notification.getId();
            pushMessages.add(new PushContent(notificationId, notification.getExposedNumber(), NotificationKind.DIGEST, content.title(), content.body(),
                    null, includedArticles.size()).toPushMessage(pushDevice.getPushToken()));
            deliveryByPushToken.put(pushDevice.getPushToken(), new DigestDelivery(pushDevice.getId(), notificationId,
                    articleIdsByDeviceId.get(pushDevice.getId()), deliveryDateByDevice.get(pushDevice)));
        }
        if (pushMessages.isEmpty()) {
            logRun(dueCounts, fallbackPicks, 0, 0, 0);
            return 0;
        }
        List<PushSendOutcome> outcomes = pushSender.send(pushMessages);
        morningDigestRecorder.recordOutcomes(outcomes, deliveryByPushToken, now);
        int acceptedCount = PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.ACCEPTED);
        logRun(dueCounts, fallbackPicks, pushMessages.size(), acceptedCount,
                PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.FAILED));
        return acceptedCount;
    }

    // 지금 회차인 기기가 있으면 0건이어도 1줄 (건수와 회차 시각만, 개인 정보 없음)
    private static void logRun(DueCounts dueCounts, ProductDigestFallback.Picks fallbackPicks, int sentCount,
                               int acceptedCount, int failedCount) {
        if (dueCounts.deviceCount == 0) {
            return;
        }
        log.info("[morning digest] run : sendableAt={}, dueDevices={}, interestedDevices={}, queuedArticles={}, "
                        + "fallbackCandidates={}, fallbackDevices={}, sent={}, accepted={}, failed={}",
                dueCounts.earliestSendableAt, dueCounts.deviceCount, dueCounts.interestedDeviceCount,
                dueCounts.queuedArticleCount, fallbackPicks.candidateCount(), fallbackPicks.articleByDeviceId().size(),
                sentCount, acceptedCount, failedCount);
    }

    /** 이번 틱에 회차가 된 기기의 건수 */
    private static final class DueCounts {

        private Instant earliestSendableAt;
        private int deviceCount;
        private int interestedDeviceCount;
        private int queuedArticleCount;

        private void add(Instant sendableAt, boolean isInterested, int articleCount) {
            if (earliestSendableAt == null || sendableAt.isBefore(earliestSendableAt)) {
                earliestSendableAt = sendableAt;
            }
            deviceCount++;
            interestedDeviceCount += isInterested ? 1 : 0;
            queuedArticleCount += articleCount;
        }
    }

    /** 기기 1대에 보낸 아침 요약: 기기, 기록 번호, 회차에서 처리한 기사(상한 밖 포함), 회차 날짜 */
    public record DigestDelivery(long pushDeviceId, long notificationId, List<Long> articleIds, LocalDate deliveryDate) {
    }
}
