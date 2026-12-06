package kr.suhsaechan.secbrief.application.story;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogNameNormalizer;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.embedding.EmbeddingVectors;
import kr.suhsaechan.secbrief.advisory.entity.ArticleEmbedding;
import kr.suhsaechan.secbrief.advisory.repository.ArticleEmbeddingRepository;
import kr.suhsaechan.secbrief.advisory.story.ArticleStory;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryCheck;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryCheckRepository;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryMember;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryMemberRepository;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryRepository;
import kr.suhsaechan.secbrief.advisory.story.ArticleStorySeparationId;
import kr.suhsaechan.secbrief.advisory.story.ArticleStorySeparationRepository;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryWriter;
import kr.suhsaechan.secbrief.advisory.story.StoryArticleSnapshot;
import kr.suhsaechan.secbrief.advisory.story.StoryJoinSource;
import kr.suhsaechan.secbrief.advisory.story.StoryMatch;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchLevel;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchPolicy;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchThresholds;
import kr.suhsaechan.secbrief.advisory.story.StoryPairKey;
import kr.suhsaechan.secbrief.application.review.story.StoryPairReviewKindHandler;
import kr.suhsaechan.secbrief.application.review.story.StoryPairReviewRecorder;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.review.ReviewActionInput;
import kr.suhsaechan.secbrief.common.review.ReviewActionLog;
import kr.suhsaechan.secbrief.common.review.ReviewQueueService;
import kr.suhsaechan.secbrief.advisory.story.StorySnapshotRow;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 같은 사건 묶기 틱 (#163): 판정 대상 > 비교 대상(±7일, 판정 끝) > 가장 강한 짝 1개 > 바로 묶음 / 후보(공통 검토 큐 STORY_PAIR) / 없음 > 판정 끝 표시
 * AI 를 부르지 않음 (CVE·제목 속 이름·카탈로그 제품·이미 있는 제목 임베딩만), 기사 제목은 로그에 남기지 않음
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArticleStoryClusterService {

    // 한 틱 판정 기사 수 상한 (첫 배포의 최근 14일분은 여러 틱에 나눠)
    static final int MAXIMUM_TARGETS_PER_TICK = 200;
    // 판정 대상 게시일 범위 (오래된 기사는 소급하지 않음)
    public static final Duration CLUSTER_LOOKBACK = Duration.ofDays(14);
    // 임베딩을 기다리는 시간 (넘으면 CVE·이름 규칙만으로 판정, 임베딩 틱 5분 + AI 대기 60분 + 여유)
    static final Duration EMBEDDING_WAIT_DURATION = Duration.ofHours(3);

    private final ArticleStoryRepository articleStoryRepository;
    private final ArticleStoryMemberRepository articleStoryMemberRepository;
    private final ArticleStoryCheckRepository articleStoryCheckRepository;
    private final ArticleStorySeparationRepository articleStorySeparationRepository;
    private final ArticleEmbeddingRepository articleEmbeddingRepository;
    private final ArticleStoryWriter articleStoryWriter;
    private final StoryPairReviewRecorder storyPairReviewRecorder;
    private final ReviewQueueService reviewQueueService;
    private final StoryClusterSettings storyClusterSettings;
    private final Clock clock;

    /** 틱 1회 (꺼져 있으면 쉼) */
    @Transactional
    public StoryClusterResult clusterPendingArticles() {
        if (!storyClusterSettings.isClusteringEnabled()) {
            return StoryClusterResult.disabled();
        }
        Instant now = clock.instant();
        List<StorySnapshotRow> targetRows = articleStoryRepository.findClusterTargets(now.minus(CLUSTER_LOOKBACK),
                now.minus(EMBEDDING_WAIT_DURATION), StoryMatchPolicy.EXCLUDED_SOURCE_CODES, Limit.of(MAXIMUM_TARGETS_PER_TICK));
        if (targetRows.isEmpty()) {
            resolvePendingPairsAlreadyInSameStory();
            return new StoryClusterResult(0, 0, 0, false);
        }
        ClusterState state = loadClusterState(targetRows);
        StoryMatchThresholds thresholds = storyClusterSettings.loadThresholds();
        int joinedCount = 0;
        int proposedCount = 0;
        for (StorySnapshotRow targetRow : targetRows) {
            StoryArticleSnapshot target = state.snapshotById().get(targetRow.articleId());
            Optional<Partner> partner = findStrongestPartner(target, state, thresholds);
            if (partner.isPresent() && partner.get().match().isAuto()) {
                joinAutomatically(target, partner.get(), state, now);
                joinedCount++;
            } else if (partner.isPresent()) {
                storyPairReviewRecorder.record(target.articleId(), partner.get().snapshot().articleId(), partner.get().match());
                proposedCount++;
            }
            articleStoryCheckRepository.save(ArticleStoryCheck.of(target.articleId(), now));
            state.checkedSnapshots().add(target);
        }
        int alreadyJoinedPairCount = resolvePendingPairsAlreadyInSameStory();
        log.info("[article story] clustered : checked={}, joined={}, proposed={}, pairsAlreadyJoined={}",
                targetRows.size(), joinedCount, proposedCount, alreadyJoinedPairCount);
        return new StoryClusterResult(targetRows.size(), joinedCount, proposedCount, false);
    }

    // 대기 후보 중 두 기사가 이미 같은 묶음이면 묶기로 처리 (처리한 사람 system, 관리자 합치기·다른 후보 묶기로 이어진 경우)
    private int resolvePendingPairsAlreadyInSameStory() {
        int resolvedCount = 0;
        for (long itemId : articleStoryMemberRepository.findPendingPairItemIdsInSameStory(StoryPairKey.REVIEW_KIND_CODE)) {
            try {
                reviewQueueService.process(itemId, StoryPairReviewKindHandler.JOIN_ACTION, ReviewActionInput.empty(),
                        ReviewActionLog.SYSTEM_ACTOR);
                resolvedCount++;
            } catch (CustomException exception) {
                log.warn("[article story] pair resolve skipped 409 : itemId={}, code={}", itemId, exception.getErrorCode().name());
            }
        }
        return resolvedCount;
    }

    // 비교 대상 중 가장 강한 짝 (묶지 않기로 한 쌍 제외, 묶음 제약에 걸리는 바로 묶음은 후보로 낮춤)
    private Optional<Partner> findStrongestPartner(StoryArticleSnapshot target, ClusterState state,
                                                   StoryMatchThresholds thresholds) {
        Partner strongestPartner = null;
        for (StoryArticleSnapshot checkedSnapshot : state.checkedSnapshots()) {
            if (Duration.between(checkedSnapshot.publishedAt(), target.publishedAt()).abs().compareTo(StoryMatchPolicy.SAME_CVE_WINDOW) > 0
                    || state.separatedPairs().contains(ArticleStorySeparationId.of(target.articleId(), checkedSnapshot.articleId()))) {
                continue;
            }
            Optional<StoryMatch> match = StoryMatchPolicy.match(target, checkedSnapshot, thresholds);
            if (match.isEmpty()) {
                continue;
            }
            StoryMatch adjustedMatch = match.get().isAuto() && !canJoinPartnerStory(target, checkedSnapshot, state)
                    ? new StoryMatch(StoryMatchLevel.CANDIDATE, match.get().reason(), match.get().score())
                    : match.get();
            if (strongestPartner == null || adjustedMatch.isStrongerThan(strongestPartner.match())) {
                strongestPartner = new Partner(checkedSnapshot, adjustedMatch);
            }
        }
        return Optional.ofNullable(strongestPartner);
    }

    private boolean canJoinPartnerStory(StoryArticleSnapshot target, StoryArticleSnapshot partner, ClusterState state) {
        Long storyId = state.storyIdByArticleId().get(partner.articleId());
        if (storyId == null) {
            return true;
        }
        StoryProgress progress = state.progressByStoryId().get(storyId);
        return StoryMatchPolicy.canJoinStory(target, progress.firstPublishedAt(), progress.articleCount(),
                progress.vulnerabilityRecordCount());
    }

    // 바로 묶기 > 같은 틱의 다음 판정이 새 묶음 상태를 보게 메모리 상태도 갱신
    private void joinAutomatically(StoryArticleSnapshot target, Partner partner, ClusterState state, Instant now) {
        boolean isPartnerNewMember = !state.storyIdByArticleId().containsKey(partner.snapshot().articleId());
        ArticleStory story = articleStoryWriter.join(target.articleId(), partner.snapshot().articleId(), partner.match(),
                StoryJoinSource.AUTO, now);
        StoryProgress previousProgress = state.progressByStoryId().get(story.getId());
        int addedVulnerabilityRecordCount = countVulnerabilityRecords(isPartnerNewMember
                ? Stream.of(target, partner.snapshot()) : Stream.of(target));
        int previousVulnerabilityRecordCount = previousProgress == null ? 0 : previousProgress.vulnerabilityRecordCount();
        state.progressByStoryId().put(story.getId(), new StoryProgress(story.getFirstPublishedAt(), story.getArticleCount(),
                previousVulnerabilityRecordCount + addedVulnerabilityRecordCount));
        state.storyIdByArticleId().put(target.articleId(), story.getId());
        state.storyIdByArticleId().put(partner.snapshot().articleId(), story.getId());
    }

    // 판정 대상 + 비교 대상 + CVE·임베딩·묶지 않을 쌍·묶음 상태를 한 번에 읽음
    private ClusterState loadClusterState(List<StorySnapshotRow> targetRows) {
        Instant earliestPublishedAt = targetRows.stream().map(StorySnapshotRow::publishedAt).min(Comparator.naturalOrder()).orElseThrow();
        Instant latestPublishedAt = targetRows.stream().map(StorySnapshotRow::publishedAt).max(Comparator.naturalOrder()).orElseThrow();
        List<StorySnapshotRow> checkedRows = articleStoryRepository.findCheckedArticlesPublishedBetween(
                earliestPublishedAt.minus(StoryMatchPolicy.SAME_CVE_WINDOW), latestPublishedAt.plus(StoryMatchPolicy.SAME_CVE_WINDOW),
                StoryMatchPolicy.EXCLUDED_SOURCE_CODES);
        Map<Long, StorySnapshotRow> rowById = new LinkedHashMap<>();
        checkedRows.forEach(row -> rowById.put(row.articleId(), row));
        targetRows.forEach(row -> rowById.put(row.articleId(), row));

        Map<Long, Set<String>> cveIdsByArticleId = loadCveIds(rowById.keySet());
        Map<Long, float[]> normalizedEmbeddingByArticleId = loadNormalizedEmbeddings(rowById.keySet());
        Map<Long, StoryArticleSnapshot> snapshotById = new HashMap<>();
        rowById.values().forEach(row -> snapshotById.put(row.articleId(), toSnapshot(row,
                cveIdsByArticleId.getOrDefault(row.articleId(), Set.of()), normalizedEmbeddingByArticleId.get(row.articleId()))));

        Set<ArticleStorySeparationId> separatedPairs = new HashSet<>();
        articleStorySeparationRepository.findAllTouching(targetRows.stream().map(StorySnapshotRow::articleId).toList())
                .forEach(separation -> separatedPairs.add(new ArticleStorySeparationId(separation.getArticleIdLow(),
                        separation.getArticleIdHigh())));
        // 관리자가 무시한 후보 쌍 (공통 검토 큐, 영구)
        articleStoryRepository.findIgnoredPairTargetKeys(StoryPairKey.REVIEW_KIND_CODE).stream()
                .flatMap(targetKey -> StoryPairKey.parse(targetKey).stream())
                .forEach(pairKey -> separatedPairs.add(pairKey.toSeparationId()));

        Map<Long, Long> storyIdByArticleId = new HashMap<>();
        Map<Long, StoryProgress> progressByStoryId = loadStoryProgress(checkedRows, snapshotById, storyIdByArticleId);
        List<StoryArticleSnapshot> checkedSnapshots = new ArrayList<>(checkedRows.stream()
                .map(row -> snapshotById.get(row.articleId())).toList());
        return new ClusterState(snapshotById, checkedSnapshots, separatedPairs, storyIdByArticleId, progressByStoryId);
    }

    // 비교 대상이 들어간 묶음: 첫 게시일·기사 수·취약점 기록 수 (묶음의 다른 구성원은 기간 밖일 수 있어 묶음 표 값을 씀)
    private Map<Long, StoryProgress> loadStoryProgress(List<StorySnapshotRow> checkedRows,
                                                       Map<Long, StoryArticleSnapshot> snapshotById,
                                                       Map<Long, Long> storyIdByArticleId) {
        List<ArticleStoryMember> checkedMembers = articleStoryMemberRepository.findAllByArticleIdIn(
                checkedRows.stream().map(StorySnapshotRow::articleId).toList());
        checkedMembers.forEach(member -> storyIdByArticleId.put(member.getArticleId(), member.getStoryId()));
        Set<Long> storyIds = new HashSet<>(storyIdByArticleId.values());
        Map<Long, Integer> vulnerabilityRecordCountByStoryId = new HashMap<>();
        articleStoryMemberRepository.findAllByStoryIdIn(storyIds).stream()
                .filter(member -> {
                    StoryArticleSnapshot snapshot = snapshotById.get(member.getArticleId());
                    return snapshot != null && snapshot.kind() == ArticleKind.VULNERABILITY;
                })
                .forEach(member -> vulnerabilityRecordCountByStoryId.merge(member.getStoryId(), 1, Integer::sum));
        Map<Long, StoryProgress> progressByStoryId = new HashMap<>();
        articleStoryRepository.findAllById(storyIds).forEach(story -> progressByStoryId.put(story.getId(),
                new StoryProgress(story.getFirstPublishedAt(), story.getArticleCount(),
                        vulnerabilityRecordCountByStoryId.getOrDefault(story.getId(), 0))));
        return progressByStoryId;
    }

    private Map<Long, Set<String>> loadCveIds(Set<Long> articleIds) {
        Map<Long, Set<String>> cveIdsByArticleId = new HashMap<>();
        for (Object[] cveIdRow : articleStoryRepository.findCveIdRows(articleIds)) {
            cveIdsByArticleId.computeIfAbsent(((Number) cveIdRow[0]).longValue(), articleId -> new HashSet<>())
                    .add((String) cveIdRow[1]);
        }
        return cveIdsByArticleId;
    }

    // 정규화할 수 없는 벡터는 없는 것으로 (이름·CVE 규칙만)
    private Map<Long, float[]> loadNormalizedEmbeddings(Set<Long> articleIds) {
        Map<Long, float[]> normalizedEmbeddingByArticleId = new HashMap<>();
        for (ArticleEmbedding articleEmbedding : articleEmbeddingRepository.findAllById(articleIds)) {
            EmbeddingVectors.toNormalized(articleEmbedding.getEmbedding())
                    .ifPresent(vector -> normalizedEmbeddingByArticleId.put(articleEmbedding.getArticleId(), vector));
        }
        return normalizedEmbeddingByArticleId;
    }

    private static StoryArticleSnapshot toSnapshot(StorySnapshotRow row, Set<String> cveIds, float[] normalizedEmbedding) {
        return new StoryArticleSnapshot(row.articleId(), row.kind(), row.sourceCode(), row.publisherName(), row.publishedAt(),
                CatalogNameNormalizer.normalize(row.subjectName()), row.productCode(), row.title(), cveIds, normalizedEmbedding);
    }

    private static int countVulnerabilityRecords(Stream<StoryArticleSnapshot> snapshots) {
        return (int) snapshots.filter(snapshot -> snapshot.kind() == ArticleKind.VULNERABILITY).count();
    }

    private record Partner(StoryArticleSnapshot snapshot, StoryMatch match) {
    }

    private record StoryProgress(Instant firstPublishedAt, int articleCount, int vulnerabilityRecordCount) {
    }

    private record ClusterState(Map<Long, StoryArticleSnapshot> snapshotById, List<StoryArticleSnapshot> checkedSnapshots,
                                Set<ArticleStorySeparationId> separatedPairs, Map<Long, Long> storyIdByArticleId,
                                Map<Long, StoryProgress> progressByStoryId) {
    }
}
