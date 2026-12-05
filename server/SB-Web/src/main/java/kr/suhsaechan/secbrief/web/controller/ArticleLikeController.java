package kr.suhsaechan.secbrief.web.controller;

import kr.suhsaechan.secbrief.application.account.SignedInUser;
import kr.suhsaechan.secbrief.application.reaction.ArticleLikeRequest;
import kr.suhsaechan.secbrief.application.reaction.ArticleLikeResponse;
import kr.suhsaechan.secbrief.application.reaction.ArticleLikeService;
import kr.suhsaechan.secbrief.application.reaction.ArticleLikeStateRequest;
import kr.suhsaechan.secbrief.application.reaction.ArticleLikeStateResponse;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import kr.suhsaechan.secbrief.web.auth.SignedInFirebaseUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 기사 좋아요 API (인증 선택, #127): 누르기·풀기(멱등, 좋아요 수 응답), 누른 기사 조회 (주인: 토큰 계정 > 설치 id)
 */
@RestController
@RequiredArgsConstructor
public class ArticleLikeController {

    private final ArticleLikeService articleLikeService;

    @PutMapping("/api/v1/articles/{articleId:\\d+}/like")
    public ApiResponse<ArticleLikeResponse> likeArticle(@PathVariable long articleId,
                                                        @SignedInFirebaseUser(isRequired = false) SignedInUser signedInUser,
                                                        @RequestBody(required = false) ArticleLikeRequest request) {
        return ApiResponse.of(articleLikeService.like(articleId, toFirebaseUid(signedInUser), request));
    }

    @DeleteMapping("/api/v1/articles/{articleId:\\d+}/like")
    public ApiResponse<ArticleLikeResponse> unlikeArticle(@PathVariable long articleId,
                                                          @SignedInFirebaseUser(isRequired = false) SignedInUser signedInUser,
                                                          @RequestBody(required = false) ArticleLikeRequest request) {
        return ApiResponse.of(articleLikeService.unlike(articleId, toFirebaseUid(signedInUser), request));
    }

    @PostMapping("/api/v1/articles/likes/state")
    public ApiResponse<ArticleLikeStateResponse> findLikedArticles(
            @SignedInFirebaseUser(isRequired = false) SignedInUser signedInUser,
            @RequestBody(required = false) ArticleLikeStateRequest request) {
        return ApiResponse.of(articleLikeService.findLikedArticles(toFirebaseUid(signedInUser), request));
    }

    private static String toFirebaseUid(SignedInUser signedInUser) {
        return signedInUser == null ? null : signedInUser.firebaseUid();
    }
}
