package kr.suhsaechan.secbrief.web.controller;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.dto.ArticleCardListResponse;
import kr.suhsaechan.secbrief.advisory.service.ArticleCardQueryService;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 번호로 기사 카드 묶음 (인증 없음, #127 비로그인 저장한 소식): ids 앞 50개만, 없는·철회된 번호는 빠짐, 요청 순서
 */
@RestController
@RequiredArgsConstructor
public class ArticleCardController {

    // 한 번에 받는 번호 수 (넘으면 앞 50개만, 거부하지 않음)
    static final int MAXIMUM_ARTICLE_ID_COUNT = 50;

    private final ArticleCardQueryService articleCardQueryService;

    @GetMapping("/api/v1/articles/by-ids")
    public ApiResponse<ArticleCardListResponse> getArticlesByIds(@RequestParam(required = false) List<Long> ids) {
        List<Long> requestedIds = ids == null ? List.of()
                : ids.stream().filter(id -> id != null).limit(MAXIMUM_ARTICLE_ID_COUNT).toList();
        return ApiResponse.of(new ArticleCardListResponse(articleCardQueryService.findCardsInRequestOrder(requestedIds)));
    }
}
