package kr.suhsaechan.secbrief.web.controller;

import kr.suhsaechan.secbrief.application.account.SignedInUser;
import kr.suhsaechan.secbrief.application.reaction.ArticleLikeResponse;
import kr.suhsaechan.secbrief.application.reaction.ArticleLikeService;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import kr.suhsaechan.secbrief.web.auth.SignedInFirebaseUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 기사 좋아요 API (인증 필수): 누르기·풀기(멱등, 좋아요 수 응답)
 */
@RestController
@RequiredArgsConstructor
public class ArticleLikeController {

    private final ArticleLikeService articleLikeService;

    @PutMapping("/api/v1/articles/{articleId:\\d+}/like")
    public ApiResponse<ArticleLikeResponse> likeArticle(@PathVariable long articleId,
                                                        @SignedInFirebaseUser SignedInUser signedInUser) {
        return ApiResponse.of(articleLikeService.like(articleId, signedInUser));
    }

    @DeleteMapping("/api/v1/articles/{articleId:\\d+}/like")
    public ApiResponse<ArticleLikeResponse> unlikeArticle(@PathVariable long articleId,
                                                          @SignedInFirebaseUser SignedInUser signedInUser) {
        return ApiResponse.of(articleLikeService.unlike(articleId, signedInUser));
    }
}
