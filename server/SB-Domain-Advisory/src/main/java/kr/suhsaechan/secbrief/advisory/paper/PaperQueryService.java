package kr.suhsaechan.secbrief.advisory.paper;

import jakarta.persistence.criteria.JoinType;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.paper.dto.PaperDetailResponse;
import kr.suhsaechan.secbrief.advisory.paper.dto.PaperPageResponse;
import kr.suhsaechan.secbrief.advisory.paper.dto.PaperSummaryResponse;
import kr.suhsaechan.secbrief.advisory.paper.dto.PaperTopicResponse;
import kr.suhsaechan.secbrief.advisory.paper.dto.PaperTopicsResponse;
import kr.suhsaechan.secbrief.advisory.paper.dto.PaperTrendResponse;
import kr.suhsaechan.secbrief.advisory.paper.dto.PaperTrendTopicResponse;
import kr.suhsaechan.secbrief.advisory.service.ArticleCursor;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.request.PageSizePolicy;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 논문 공개 조회 (#193): 분야 목록, 목록(분야·출처 조건, 최신 게시순 커서), 상세, 주간 트렌드
 * 숨긴 논문은 어디에도 보이지 않음 (상세는 RESOURCE_NOT_FOUND), 초록 원문은 응답에 없음
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaperQueryService {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAXIMUM_PAGE_SIZE = 50;
    private static final Sort LATEST_FIRST = Sort.by(Sort.Order.desc("publishedAt"), Sort.Order.desc("id"));

    private final PaperRepository paperRepository;
    private final PaperTopicQueryService paperTopicQueryService;
    private final PaperTrendWeekRepository paperTrendWeekRepository;

    public PaperTopicsResponse findTopics() {
        return new PaperTopicsResponse(paperTopicQueryService.findVisibleTopics().stream()
                .map(PaperTopicResponse::from)
                .toList());
    }

    /**
     * 목록 1쪽: 조건(분야·출처) + 커서 뒤 > 1건 더 읽어 다음 쪽 판정
     * size: 없거나 범위 밖이면 기본·상한으로 맞춤, 깨진 커서는 INVALID_CURSOR
     */
    public PaperPageResponse findPapers(String topicCode, String sourceCode, String cursor, Integer size) {
        int pageSize = PageSizePolicy.toClampedPageSize(size, DEFAULT_PAGE_SIZE, MAXIMUM_PAGE_SIZE);
        Specification<Paper> condition = Specification.allOf(isVisible(), hasTopic(topicCode), hasSource(sourceCode),
                isBefore(cursor == null || cursor.isBlank() ? null : ArticleCursor.decode(cursor)));
        List<Paper> papers = paperRepository.findAll(condition, PageRequest.of(0, pageSize + 1, LATEST_FIRST)).getContent();
        boolean hasNextPage = papers.size() > pageSize;
        List<Paper> pagePapers = hasNextPage ? papers.subList(0, pageSize) : papers;
        String nextCursor = hasNextPage
                ? ArticleCursor.encode(pagePapers.get(pageSize - 1).getPublishedAt(), pagePapers.get(pageSize - 1).getId())
                : null;
        return new PaperPageResponse(pagePapers.stream().map(PaperSummaryResponse::from).toList(), nextCursor);
    }

    public PaperDetailResponse findPaper(long paperId) {
        Paper paper = paperRepository.findById(paperId)
                .filter(foundPaper -> !foundPaper.isHidden())
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
        return PaperDetailResponse.from(paper);
    }

    /**
     * 주간 트렌드: 고른 주(없으면 트렌드가 있는 가장 최근 주) > 보이는 분야별 건수·증감·게시된 단락·대표 논문 (논문 많은 순)
     * 고른 주에 트렌드가 없으면 PAPER_TREND_NOT_FOUND
     */
    public PaperTrendResponse findTrend(LocalDate requestedWeekStartDate) {
        List<LocalDate> weekStartDates = paperTrendWeekRepository.findWeekStartDates();
        if (weekStartDates.isEmpty() && requestedWeekStartDate == null) {
            return new PaperTrendResponse(null, null, 0, 0, List.of(), List.of());
        }
        LocalDate weekStartDate = requestedWeekStartDate == null ? weekStartDates.get(0) : requestedWeekStartDate;
        if (!weekStartDates.contains(weekStartDate)) {
            throw new CustomException(ErrorCode.PAPER_TREND_NOT_FOUND);
        }
        Map<String, PaperTopic> topicByCode = paperTopicQueryService.findVisibleTopics().stream()
                .collect(Collectors.toMap(PaperTopic::getCode, Function.identity()));
        List<PaperTrendWeek> trendWeeks = paperTrendWeekRepository.findAllByWeekStartDate(weekStartDate).stream()
                .filter(trendWeek -> topicByCode.containsKey(trendWeek.getTopicCode()))
                .sorted(Comparator.comparingInt(PaperTrendWeek::getPaperCount).reversed()
                        .thenComparingInt(trendWeek -> topicByCode.get(trendWeek.getTopicCode()).getDisplayOrder()))
                .toList();
        Map<Long, Paper> representativePaperById = findVisiblePapersById(trendWeeks.stream()
                .flatMap(trendWeek -> trendWeek.getRepresentativePaperIdList().stream())
                .distinct()
                .toList());
        List<PaperTrendTopicResponse> topicResponses = trendWeeks.stream()
                .map(trendWeek -> toTrendTopicResponse(trendWeek, topicByCode.get(trendWeek.getTopicCode()),
                        representativePaperById))
                .toList();
        return new PaperTrendResponse(weekStartDate, weekStartDate.plusDays(6),
                trendWeeks.stream().mapToInt(PaperTrendWeek::getPaperCount).sum(),
                trendWeeks.stream().mapToInt(PaperTrendWeek::getPreviousWeekCount).sum(), topicResponses, weekStartDates);
    }

    /** 숨기지 않은 논문 (id > 논문, 출처 함께 읽음): 트렌드 대표 논문·묶음 알림 상세 */
    public Map<Long, Paper> findVisiblePapersById(List<Long> paperIds) {
        if (paperIds.isEmpty()) {
            return Map.of();
        }
        return paperRepository.findAllWithSourceByIdIn(paperIds).stream()
                .filter(paper -> !paper.isHidden())
                .collect(Collectors.toMap(Paper::getId, Function.identity()));
    }

    private static PaperTrendTopicResponse toTrendTopicResponse(PaperTrendWeek trendWeek, PaperTopic topic,
                                                                Map<Long, Paper> paperById) {
        List<PaperSummaryResponse> representativePapers = trendWeek.getRepresentativePaperIdList().stream()
                .map(paperById::get)
                .filter(Objects::nonNull)
                .map(PaperSummaryResponse::from)
                .toList();
        return new PaperTrendTopicResponse(topic.getCode(), topic.getName(), trendWeek.getPaperCount(),
                trendWeek.getPreviousWeekCount(), trendWeek.getPaperCount() - trendWeek.getPreviousWeekCount(),
                trendWeek.isSummaryPublished() ? trendWeek.getTrendSummary() : null, representativePapers);
    }

    // 목록 조건: 숨기지 않음 + 출처 함께 읽기 (카드에 출처 이름)
    private static Specification<Paper> isVisible() {
        return (root, query, builder) -> {
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                root.fetch("source", JoinType.INNER);
            }
            return builder.isNull(root.get("hiddenAt"));
        };
    }

    private static Specification<Paper> hasTopic(String topicCode) {
        return (root, query, builder) -> topicCode == null || topicCode.isBlank()
                ? null
                : builder.equal(root.get("topicCode"), topicCode);
    }

    private static Specification<Paper> hasSource(String sourceCode) {
        return (root, query, builder) -> sourceCode == null || sourceCode.isBlank()
                ? null
                : builder.equal(root.get("source").get("code"), sourceCode);
    }

    // 커서 뒤: (게시일, id) 가 커서보다 앞선 행 (최신순)
    private static Specification<Paper> isBefore(ArticleCursor cursor) {
        return (root, query, builder) -> cursor == null
                ? null
                : builder.or(builder.lessThan(root.get("publishedAt"), cursor.publishedAt()),
                        builder.and(builder.equal(root.get("publishedAt"), cursor.publishedAt()),
                                builder.lessThan(root.get("id"), cursor.id())));
    }
}
