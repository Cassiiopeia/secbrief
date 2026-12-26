package kr.suhsaechan.secbrief.application.notification;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.application.story.StoryAlertDeduplicator;
import kr.suhsaechan.secbrief.application.story.StoryAlertDuplicates;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 제품 관심의 대신 글 (#410): 관심 제품이 속한 분야의 주요 글 1건
 * 요약 시각 직전 24시간에 수집되고 요약 시각까지 판정된 글만 (없으면 그날은 안 보냄, 낮에 "아침 요약"이 가지 않게)
 * 알림 판정이 끝난 글만 (판정 전 글은 나중에 대기분에 들어가 두 번 갈 수 있음), 이미 받은 글·같은 사건은 뺌
 */
@Component
@RequiredArgsConstructor
public class ProductDigestFallback {

    // 고르는 순서: 악용 중 > CVSS 높은 것 > 최신 게시
    private static final Comparator<Article> PICK_ORDER = Comparator.comparing((Article article) -> !article.isKev())
            .thenComparing(Article::getCvssScore, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(Article::getPublishedAt, Comparator.reverseOrder());

    private final ArticleRepository articleRepository;
    private final NotificationRepository notificationRepository;
    private final StoryAlertDeduplicator storyAlertDeduplicator;

    /**
     * 기기마다 대신 글 1건 (없는 기기는 결과에서 빠짐) + 살펴본 후보 글 수
     *
     * @param interestsByDeviceId    대신 글이 필요한 기기의 관심 기술
     * @param excludedIdsByDeviceId  아직 대기 중이라 빼야 하는 글
     * @param sendableAtByDeviceId   기기의 이번 회차 요약 시각
     */
    public Picks findByDeviceId(Map<Long, AlertInterests> interestsByDeviceId,
                                             Map<Long, Set<Long>> excludedIdsByDeviceId,
                                             Map<Long, Instant> sendableAtByDeviceId, TagCatalog catalog,
                                             Instant now) {
        if (interestsByDeviceId.isEmpty()) {
            return new Picks(0, Map.of());
        }
        Instant earliestSendableAt = sendableAtByDeviceId.values().stream().min(Comparator.naturalOrder()).orElse(now);
        List<Article> candidates = articleRepository
                .findDigestFallbackCandidates(earliestSendableAt.minus(DigestBroadening.FALLBACK_LOOKBACK_DURATION)).stream()
                .filter(ProductDigestFallback::isFallbackCandidate)
                .sorted(PICK_ORDER)
                .toList();
        if (candidates.isEmpty()) {
            return new Picks(0, Map.of());
        }
        List<Long> candidateIds = candidates.stream().map(Article::getId).toList();
        // 이미 보낸 글: 공통 기록(기기 번호 없음)은 모든 기기, 전용 기록은 그 기기
        Set<Long> sharedSentIds = new HashSet<>();
        Map<Long, Set<Long>> sentIdsByDeviceId = new HashMap<>();
        for (Object[] sentRow : notificationRepository.findSentArticleRows(candidateIds, interestsByDeviceId.keySet())) {
            long articleId = ((Number) sentRow[1]).longValue();
            if (sentRow[0] == null) {
                sharedSentIds.add(articleId);
            } else {
                sentIdsByDeviceId.computeIfAbsent(((Number) sentRow[0]).longValue(), deviceId -> new HashSet<>())
                        .add(articleId);
            }
        }
        StoryAlertDuplicates storyDuplicates = storyAlertDeduplicator.load(candidateIds, now);
        Map<Long, Article> articleByDeviceId = new LinkedHashMap<>();
        interestsByDeviceId.forEach((deviceId, interests) -> {
            Set<String> fieldCodes = findProductFieldCodes(interests, catalog);
            candidates.stream()
                    .filter(article -> isInFields(article, fieldCodes))
                    .filter(article -> isReadyAt(article, sendableAtByDeviceId.get(deviceId)))
                    .filter(article -> !sharedSentIds.contains(article.getId())
                            && !sentIdsByDeviceId.getOrDefault(deviceId, Set.of()).contains(article.getId())
                            && !excludedIdsByDeviceId.getOrDefault(deviceId, Set.of()).contains(article.getId())
                            && !storyDuplicates.isDuplicateForDevice(article.getId(), deviceId, new HashSet<>()))
                    .findFirst()
                    .ifPresent(article -> articleByDeviceId.put(deviceId, article));
        });
        return new Picks(candidates.size(), articleByDeviceId);
    }

    /** 후보 글 수, 기기 번호 > 대신 글 */
    public record Picks(int candidateCount, Map<Long, Article> articleByDeviceId) {
    }

    /** 대신 글이 될 수 있는 글: 뉴스·철회 아닌 주요 글, 처음 수집 때 이미 오래된 글 제외 */
    public static boolean isFallbackCandidate(Article article) {
        return article.getKind() != ArticleKind.NEWS
                && article.getClassificationState().isNotable()
                && !article.getSourceChangeState().isWithdrawn()
                && !article.isOldAtCollection();
    }

    // 요약 시각 직전 24시간에 수집 + 요약 시각까지 알림 판정 끝
    private static boolean isReadyAt(Article article, Instant sendableAt) {
        return article.getCollectedAt().isAfter(sendableAt.minus(DigestBroadening.FALLBACK_LOOKBACK_DURATION))
                && !article.getUrgentNotifiedAt().isAfter(sendableAt);
    }

    public static boolean isInFields(Article article, Collection<String> fieldCodes) {
        String fieldCode = article.getClassificationState().getFieldCode();
        return fieldCode != null && fieldCodes.contains(fieldCode);
    }

    /** 관심 제품 code > 그 제품들이 속한 분야 code */
    public static Set<String> findProductFieldCodes(AlertInterests interests, TagCatalog catalog) {
        return interests.productCodes().stream()
                .map(productCode -> catalog.find(CatalogTagKind.PRODUCT, productCode)
                        .map(entry -> entry.fieldCode()).orElse(null))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }
}
