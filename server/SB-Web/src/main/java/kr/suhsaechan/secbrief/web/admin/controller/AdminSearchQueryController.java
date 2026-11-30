package kr.suhsaechan.secbrief.web.admin.controller;

import java.util.List;
import kr.suhsaechan.secbrief.application.admin.search.AdminSearchQueryService;
import kr.suhsaechan.secbrief.application.review.search.SearchMissReviewKindHandler;
import kr.suhsaechan.secbrief.common.review.query.ReviewQueueQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 검색어 현황 (#166): 기간 숫자(검색·0건·바로 다시 검색 비율), 인기 검색어, 실패 많은 검색어, 검색 실패 검토 큐(공통 조각)
 * 큐 처리 POST 는 공통 검토 큐 주소 (AdminReviewController), 처리 뒤 이 화면으로 돌아옴
 */
@Controller
@RequiredArgsConstructor
public class AdminSearchQueryController {

    private static final String SEARCH_QUERIES_PATH = "/admin/search-queries";
    static final int PENDING_LIMIT = 50;
    static final int RESOLVED_LIMIT = 20;

    private final AdminSearchQueryService adminSearchQueryService;
    private final ReviewQueueQueryService reviewQueueQueryService;

    @GetMapping(SEARCH_QUERIES_PATH)
    public String showSearchQueries(@RequestParam(required = false) Integer days, Model model) {
        int periodDays = AdminSearchQueryService.toPeriodDays(days);
        List<String> kindCodes = List.of(SearchMissReviewKindHandler.KIND_CODE);
        model.addAttribute("periodDays", periodDays);
        model.addAttribute("periodDayOptions", AdminSearchQueryService.PERIOD_DAYS);
        model.addAttribute("summary", adminSearchQueryService.loadSummary(periodDays));
        model.addAttribute("popularRows", adminSearchQueryService.loadPopularRows(periodDays));
        model.addAttribute("failingRows", adminSearchQueryService.loadFailingRows(periodDays));
        model.addAttribute("kindSummary", reviewQueueQueryService.findKindSummary(SearchMissReviewKindHandler.KIND_CODE).orElse(null));
        model.addAttribute("pendingItems", reviewQueueQueryService.loadPendingItemViews(kindCodes, PENDING_LIMIT));
        model.addAttribute("resolvedItems", reviewQueueQueryService.loadResolvedItemViews(kindCodes, RESOLVED_LIMIT));
        model.addAttribute("returnPath", SEARCH_QUERIES_PATH + "?days=" + periodDays);
        return "admin/search-queries";
    }
}
