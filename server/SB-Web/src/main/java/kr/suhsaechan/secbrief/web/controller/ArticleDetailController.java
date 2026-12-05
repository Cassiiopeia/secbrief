package kr.suhsaechan.secbrief.web.controller;

import kr.suhsaechan.secbrief.advisory.dto.ArticleDetailResponse;
import kr.suhsaechan.secbrief.advisory.service.ArticleDetailQueryService;
import kr.suhsaechan.secbrief.application.account.SignedInUser;
import kr.suhsaechan.secbrief.application.reaction.ArticleLikeService;
import kr.suhsaechan.secbrief.application.reaction.ArticleViewerService;
import kr.suhsaechan.secbrief.web.auth.SignedInFirebaseUser;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 기사 상세(브리프) API (인증 선택: 유효한 토큰이면 viewer, 틀리거나 만료되면 null): AI 요약 + 원문에 있는 사실 값 + 관련 기사, 없는 id 는 RESOURCE_NOT_FOUND
 * 목록·이미지는 ArticleController (같은 /api/v1/articles 아래), 좋아요 수(#127)·보는 계정 상태(#240)는 회원 도메인 값을 더해 줌
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/articles")
public class ArticleDetailController {

    private final ArticleDetailQueryService articleDetailQueryService;
    private final ArticleLikeService articleLikeService;
    private final ArticleViewerService articleViewerService;

    @GetMapping("/{articleId}")
    public ApiResponse<ArticleDetailResponse> getArticleDetail(
            @PathVariable Long articleId,
            @SignedInFirebaseUser(isRequired = false, isInvalidTokenIgnored = true) SignedInUser signedInUser) {
        ArticleDetailResponse articleDetail = articleDetailQueryService.findArticleDetail(articleId);
        return ApiResponse.of(articleDetail.withReactions(articleLikeService.countLikes(articleId),
                articleViewerService.findViewer(articleId, signedInUser)));
    }
}
