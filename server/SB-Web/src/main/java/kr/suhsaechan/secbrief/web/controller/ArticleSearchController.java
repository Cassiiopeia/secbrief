package kr.suhsaechan.secbrief.web.controller;

import kr.suhsaechan.secbrief.advisory.dto.ArticleSearchResponse;
import kr.suhsaechan.secbrief.advisory.search.ArticleSearchService;
import kr.suhsaechan.secbrief.application.search.SearchQueryStatsCounter;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 기사 검색 API (인증 없음): query 필수(trim 후 2~100자), size 기본 30·최대 50 (넘으면 50, 1 미만이면 기본값), 질의 길이가 벗어나면 INVALID_REQUEST
 * 응답 searchMode 는 실제 방식 (SEMANTIC·KEYWORD), previousQuery 선택 = 30초 안 이어 찾기의 앞 검색어 (집계만, #166)
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/articles")
public class ArticleSearchController {

    private final ArticleSearchService articleSearchService;
    private final SearchQueryStatsCounter searchQueryStatsCounter;

    @GetMapping("/search")
    public ApiResponse<ArticleSearchResponse> searchArticles(
            @RequestParam String query,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String previousQuery) {
        ArticleSearchResponse response = articleSearchService.search(query, size);
        searchQueryStatsCounter.record(query.strip(), response.items().size(), previousQuery);
        return ApiResponse.of(response);
    }
}
