package kr.suhsaechan.secbrief.application.notification;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.member.account.AccountAlertSettings;
import kr.suhsaechan.secbrief.member.account.AccountCveSubscriptionRepository;
import kr.suhsaechan.secbrief.member.account.AccountFollowedArticleRepository;
import kr.suhsaechan.secbrief.member.entity.DigestItem;
import kr.suhsaechan.secbrief.member.entity.HeldPush;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.entity.NotificationArticle;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.repository.DigestItemRepository;
import kr.suhsaechan.secbrief.member.repository.HeldPushRepository;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 대기 중인 알림(보류분, 아침 요약 대기분): 보내는 시점의 설정·계정 상태로 다시 판정, 원하지 않게 된 것은 지움
 * 기준: 공지는 항상, 긴급 알림·요약은 지금 설정의 알림 판정, CVE 변경·관심 사안은 지금 연결된 계정의 구독
 */
@Component
@RequiredArgsConstructor
public class QueuedAlertRelevance {

    private final PushDeviceRepository pushDeviceRepository;
    private final HeldPushRepository heldPushRepository;
    private final DigestItemRepository digestItemRepository;
    private final NotificationRepository notificationRepository;
    private final ArticleRepository articleRepository;
    private final AccountCveSubscriptionRepository accountCveSubscriptionRepository;
    private final AccountFollowedArticleRepository accountFollowedArticleRepository;
    private final AccountAlertSettingsLookup accountAlertSettingsLookup;
    private final DigestBroadening digestBroadening;
    private final TagCatalogProvider tagCatalogProvider;

    @Transactional
    public Map<PushDevice, List<HeldPush>> removeUnwantedHeldPushes(Map<PushDevice, List<HeldPush>> heldPushesByDevice) {
        Map<Long, DeviceState> stateByDeviceId = findDeviceStates(
                heldPushesByDevice.keySet().stream().map(PushDevice::getId).toList());
        Map<Long, Notification> notificationById = notificationRepository.findAllById(heldPushesByDevice.values().stream()
                        .flatMap(List::stream).map(HeldPush::getNotificationId).distinct().toList()).stream()
                .collect(Collectors.toMap(Notification::getId, Function.identity()));
        Map<PushDevice, List<HeldPush>> wantedByDevice = new LinkedHashMap<>();
        List<Long> unwantedIds = new ArrayList<>();
        TagCatalog catalog = tagCatalogProvider.getCatalog();
        heldPushesByDevice.forEach((pushDevice, heldPushes) -> {
            DeviceState state = stateByDeviceId.get(pushDevice.getId());
            for (HeldPush heldPush : heldPushes) {
                if (state != null && isWanted(heldPush, notificationById.get(heldPush.getNotificationId()), state, catalog)) {
                    wantedByDevice.computeIfAbsent(pushDevice, key -> new ArrayList<>()).add(heldPush);
                } else {
                    unwantedIds.add(heldPush.getId());
                }
            }
        });
        if (!unwantedIds.isEmpty()) {
            heldPushRepository.deleteAllByIdInBatch(unwantedIds);
        }
        return wantedByDevice;
    }

    @Transactional
    public Map<Long, List<DigestItem>> removeUnwantedDigestItems(Map<Long, List<DigestItem>> itemsByDeviceId) {
        Map<Long, DeviceState> stateByDeviceId = findDeviceStates(itemsByDeviceId.keySet().stream().toList());
        Map<Long, Article> articleById = findArticlesById(itemsByDeviceId.values().stream().flatMap(List::stream)
                .map(item -> item.getId().getArticleId()).distinct().toList());
        TagCatalog catalog = tagCatalogProvider.getCatalog();
        Map<Long, List<DigestItem>> wantedByDeviceId = new LinkedHashMap<>();
        itemsByDeviceId.forEach((deviceId, items) -> {
            DeviceState state = stateByDeviceId.get(deviceId);
            if (state == null) {
                return;
            }
            List<Long> unwantedArticleIds = new ArrayList<>();
            for (DigestItem item : items) {
                Article article = articleById.get(item.getId().getArticleId());
                if (article != null && isRouted(article, state.settings(), catalog)) {
                    wantedByDeviceId.computeIfAbsent(deviceId, key -> new ArrayList<>()).add(item);
                } else {
                    unwantedArticleIds.add(item.getId().getArticleId());
                }
            }
            if (!unwantedArticleIds.isEmpty()) {
                digestItemRepository.deleteSent(deviceId, unwantedArticleIds);
            }
        });
        return wantedByDeviceId;
    }

    private boolean isWanted(HeldPush heldPush, Notification notification, DeviceState state, TagCatalog catalog) {
        Long accountId = state.accountId();
        return switch (heldPush.getNotificationKind()) {
            case NOTICE -> true;
            case CVE_CHANGE -> accountId != null && isCveSubscribed(accountId, heldPush.getArticleId());
            case FOLLOWED_STORY_UPDATE -> accountId != null && heldPush.getArticleId() != null
                    && accountFollowedArticleRepository.isStoryAlertWanted(accountId, heldPush.getArticleId());
            case ALERT, DIGEST, PAPER_DIGEST -> notification != null && isAnyArticleRouted(notification, state, catalog);
        };
    }

    private boolean isCveSubscribed(long accountId, Long articleId) {
        return articleId != null && articleRepository.findById(articleId)
                .map(article -> article.getCveId() != null
                        && accountCveSubscriptionRepository.isSubscribed(accountId, article.getCveId()))
                .orElse(false);
    }

    private boolean isAnyArticleRouted(Notification notification, DeviceState state, TagCatalog catalog) {
        List<Long> articleIds = notification.getArticles().stream().map(NotificationArticle::getArticleId).toList();
        return findArticlesById(articleIds).values().stream()
                .anyMatch(article -> isRouted(article, state.settings(), catalog));
    }

    private boolean isRouted(Article article, DeviceAlertSettings settings, TagCatalog catalog) {
        AlertRoute route = AlertRoutingPolicy.route(AlertCandidate.from(article, catalog), settings,
                digestBroadening.isEnabled()).route();
        return route != AlertRoute.NONE;
    }

    private Map<Long, Article> findArticlesById(List<Long> articleIds) {
        return articleRepository.findAllById(articleIds).stream()
                .collect(Collectors.toMap(Article::getId, Function.identity()));
    }

    // 기기 번호 > 지금 알림 설정(연결 계정이면 계정 값)과 계정 (지워진 기기는 없음)
    private Map<Long, DeviceState> findDeviceStates(List<Long> deviceIds) {
        List<PushDevice> pushDevices = pushDeviceRepository.findAllById(deviceIds);
        Map<Long, AccountAlertSettings> accountSettingsByDeviceId = accountAlertSettingsLookup.findByDeviceId(pushDevices);
        return pushDevices.stream().collect(Collectors.toMap(PushDevice::getId, pushDevice -> new DeviceState(
                DeviceAlertSettings.from(pushDevice, accountSettingsByDeviceId.get(pushDevice.getId())),
                pushDevice.getAccountId())));
    }

    private record DeviceState(DeviceAlertSettings settings, Long accountId) {
    }
}
