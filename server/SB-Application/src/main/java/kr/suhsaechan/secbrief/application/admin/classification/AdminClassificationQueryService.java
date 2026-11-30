package kr.suhsaechan.secbrief.application.admin.classification;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTopic;
import kr.suhsaechan.secbrief.advisory.catalog.proposal.CatalogProposalRecorder;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.application.admin.catalog.AdminCatalogTopicService;
import kr.suhsaechan.secbrief.common.review.query.ReviewItemView;
import kr.suhsaechan.secbrief.common.review.query.ReviewKindSummary;
import kr.suhsaechan.secbrief.common.review.query.ReviewQueueQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 분류 현황 화면 값 조립: 숫자(후보 대기·추천은 공통 검토 큐), 주제별 건수(카탈로그 순서 + 카탈로그에 없는 code 뒤에), 후보 목록(공통 검토 큐)
 * 분야 분포·분류 근거는 관심 기술·분류 화면 (AdminInterestOverview)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminClassificationQueryService {

    // 후보 종류 3개 (주제·분야·제품) 순서 그대로 필터 탭
    public static final List<CatalogTagKind> PROPOSAL_KINDS =
            List.of(CatalogTagKind.TOPIC, CatalogTagKind.FIELD, CatalogTagKind.PRODUCT);
    // 주제별 "최근" 건수 구간
    static final Duration RECENT_WINDOW = Duration.ofDays(30);
    static final int PENDING_PROPOSAL_LIMIT = 100;
    static final int RESOLVED_PROPOSAL_LIMIT = 20;

    private final AdminClassificationQueryRepository adminClassificationQueryRepository;
    private final AdminCatalogTopicService adminCatalogTopicService;
    private final ReviewQueueQueryService reviewQueueQueryService;
    private final Clock clock;

    public AdminClassificationSummary loadSummary() {
        List<ReviewKindSummary> proposalKindSummaries = loadProposalKindSummaries();
        return adminClassificationQueryRepository.loadSummary(
                proposalKindSummaries.stream().mapToLong(ReviewKindSummary::pendingCount).sum(),
                proposalKindSummaries.stream().mapToLong(ReviewKindSummary::recommendedCount).sum());
    }

    /** 후보 종류 3개 현황 (주제·분야·제품 순, 추천 기준·이름은 종류 데이터) */
    public List<ReviewKindSummary> loadProposalKindSummaries() {
        return reviewQueueQueryService.loadKindSummaries(toReviewKindCodes(PROPOSAL_KINDS));
    }

    /** 주제별 건수: 카탈로그 주제(숨김 포함) 순서대로 0건 포함 > 카탈로그에 없는 code (예전 값) */
    public List<AdminTopicCountRow> loadTopicCountRows() {
        Map<String, long[]> countsByTopic = adminClassificationQueryRepository.loadTopicCounts(
                clock.instant().minus(RECENT_WINDOW));
        List<CatalogTopic> catalogTopics = adminCatalogTopicService.findAll();
        List<AdminTopicCountRow> rows = new ArrayList<>();
        for (CatalogTopic catalogTopic : catalogTopics) {
            long[] counts = countsByTopic.getOrDefault(catalogTopic.getCode(), new long[3]);
            rows.add(new AdminTopicCountRow(catalogTopic.getCode(), catalogTopic.getName(), catalogTopic.isVisible(),
                    counts[0], counts[1], counts[2]));
        }
        Set<String> catalogCodes = catalogTopics.stream().map(CatalogTopic::getCode).collect(Collectors.toSet());
        countsByTopic.forEach((code, counts) -> {
            if (!catalogCodes.contains(code)) {
                rows.add(new AdminTopicCountRow(code, code, false, counts[0], counts[1], counts[2]));
            }
        });
        return rows;
    }

    /** 대기 후보 + 처리 메뉴 (종류 null 이면 3종 전체) */
    public List<ReviewItemView> loadPendingProposals(CatalogTagKind kind) {
        return reviewQueueQueryService.loadPendingItemViews(toReviewKindCodes(kind == null ? PROPOSAL_KINDS : List.of(kind)),
                PENDING_PROPOSAL_LIMIT);
    }

    /** 최근 처리한 후보 (3종, 최근 20개) */
    public List<ReviewItemView> loadResolvedProposals() {
        return reviewQueueQueryService.loadResolvedItemViews(toReviewKindCodes(PROPOSAL_KINDS), RESOLVED_PROPOSAL_LIMIT);
    }

    private static List<String> toReviewKindCodes(List<CatalogTagKind> kinds) {
        return kinds.stream().map(CatalogProposalRecorder::toReviewKindCode).toList();
    }
}
