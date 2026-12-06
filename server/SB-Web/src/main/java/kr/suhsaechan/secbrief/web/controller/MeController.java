package kr.suhsaechan.secbrief.web.controller;

import org.springframework.web.bind.annotation.RequestParam;
import kr.suhsaechan.secbrief.application.reaction.LikedArticleListResponse;
import kr.suhsaechan.secbrief.application.reaction.ArticleLikeService;
import kr.suhsaechan.secbrief.application.account.FollowedStoryListResponse;
import kr.suhsaechan.secbrief.application.account.FollowedStoryAlertResponse;
import kr.suhsaechan.secbrief.application.account.FollowedStoryAlertRequest;
import kr.suhsaechan.secbrief.application.account.FollowedArticleResponse;
import kr.suhsaechan.secbrief.application.account.AccountCveSubscriptionService;
import kr.suhsaechan.secbrief.application.account.AccountFollowedArticleService;
import kr.suhsaechan.secbrief.application.account.CveSubscriptionListResponse;
import kr.suhsaechan.secbrief.application.account.CveSubscriptionResponse;
import jakarta.validation.Valid;
import kr.suhsaechan.secbrief.application.account.AccountAlertSettingsService;
import kr.suhsaechan.secbrief.application.account.AccountCveResponseService;
import kr.suhsaechan.secbrief.application.account.AccountDeletionService;
import kr.suhsaechan.secbrief.application.account.CveResponseListResponse;
import kr.suhsaechan.secbrief.application.account.CveResponseRequest;
import kr.suhsaechan.secbrief.application.account.CveResponseResponse;
import kr.suhsaechan.secbrief.application.account.AccountDeviceStateMergeService;
import kr.suhsaechan.secbrief.application.account.AccountStateResponse;
import kr.suhsaechan.secbrief.application.account.DeviceStateRequest;
import kr.suhsaechan.secbrief.application.account.AccountInterestToggleRequest;
import kr.suhsaechan.secbrief.application.account.AccountReadArticleService;
import kr.suhsaechan.secbrief.application.account.AccountSavedArticleService;
import kr.suhsaechan.secbrief.application.account.AccountStateService;
import kr.suhsaechan.secbrief.application.account.MeStateResponse;
import kr.suhsaechan.secbrief.application.account.ReadArticlesRequest;
import kr.suhsaechan.secbrief.application.account.SavedArticleCardListResponse;
import kr.suhsaechan.secbrief.application.account.SavedArticleResponse;
import kr.suhsaechan.secbrief.application.account.SignedInUser;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import kr.suhsaechan.secbrief.member.dto.DigestSettingsRequest;
import kr.suhsaechan.secbrief.member.dto.DigestSettingsResponse;
import kr.suhsaechan.secbrief.member.dto.InterestsRequest;
import kr.suhsaechan.secbrief.member.dto.InterestsResponse;
import kr.suhsaechan.secbrief.member.dto.PushDeviceResponse;
import kr.suhsaechan.secbrief.web.auth.SignedInFirebaseUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 내 계정 API (인증 필수, #127): 상태, 저장한 소식, 좋아요한 소식, 관심 사안(#240), CVE 대응 기록(#243), 읽은 소식, 관심 기술·받는 방식, 계정 삭제
 * 계정이 없으면 ACCOUNT_NOT_FOUND (삭제만 계정이 없어도 204)
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/me")
public class MeController {

    private final AccountStateService accountStateService;
    private final AccountSavedArticleService accountSavedArticleService;
    private final AccountReadArticleService accountReadArticleService;
    private final AccountAlertSettingsService accountAlertSettingsService;
    private final AccountDeletionService accountDeletionService;
    private final AccountDeviceStateMergeService accountDeviceStateMergeService;
    private final AccountFollowedArticleService accountFollowedArticleService;
    private final AccountCveResponseService accountCveResponseService;
    private final AccountCveSubscriptionService accountCveSubscriptionService;
    private final ArticleLikeService articleLikeService;

    @GetMapping("/state")
    public ApiResponse<MeStateResponse> findState(@SignedInFirebaseUser SignedInUser signedInUser) {
        return ApiResponse.of(accountStateService.findState(signedInUser));
    }

    /** 기기 값 옮기기 응답: 본문 있으면 옮기기, 없으면 옮기지 않기 */
    @PostMapping("/device-state-merge")
    public ApiResponse<AccountStateResponse> answerDeviceStateMerge(@SignedInFirebaseUser SignedInUser signedInUser,
                                                                    @Valid @RequestBody(required = false) DeviceStateRequest request) {
        return ApiResponse.of(accountDeviceStateMergeService.answer(signedInUser, request));
    }

    @PutMapping("/saved-articles/{articleId:\\d+}")
    public ApiResponse<SavedArticleResponse> saveArticle(@SignedInFirebaseUser SignedInUser signedInUser,
                                                         @PathVariable long articleId) {
        return ApiResponse.of(accountSavedArticleService.saveArticle(signedInUser, articleId));
    }

    @DeleteMapping("/saved-articles/{articleId:\\d+}")
    public ResponseEntity<Void> unsaveArticle(@SignedInFirebaseUser SignedInUser signedInUser, @PathVariable long articleId) {
        accountSavedArticleService.unsaveArticle(signedInUser, articleId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/saved-articles")
    public ApiResponse<SavedArticleCardListResponse> findSavedArticles(@SignedInFirebaseUser SignedInUser signedInUser) {
        return ApiResponse.of(accountSavedArticleService.findSavedArticles(signedInUser));
    }

    @GetMapping("/liked-articles")
    public ApiResponse<LikedArticleListResponse> findLikedArticles(@SignedInFirebaseUser SignedInUser signedInUser,
                                                                   @RequestParam(required = false) String cursor) {
        return ApiResponse.of(articleLikeService.findLikedArticles(signedInUser, cursor));
    }

    @PutMapping("/followed-articles/{articleId:\\d+}")
    public ApiResponse<FollowedArticleResponse> followArticle(@SignedInFirebaseUser SignedInUser signedInUser,
                                                              @PathVariable long articleId) {
        return ApiResponse.of(accountFollowedArticleService.follow(signedInUser, articleId));
    }

    @DeleteMapping("/followed-articles/{articleId:\\d+}")
    public ApiResponse<FollowedArticleResponse> unfollowArticle(@SignedInFirebaseUser SignedInUser signedInUser,
                                                                @PathVariable long articleId) {
        return ApiResponse.of(accountFollowedArticleService.unfollow(signedInUser, articleId));
    }

    @GetMapping("/followed-stories")
    public ApiResponse<FollowedStoryListResponse> findFollowedStories(@SignedInFirebaseUser SignedInUser signedInUser) {
        return ApiResponse.of(accountFollowedArticleService.findFollowedStories(signedInUser));
    }

    @PutMapping("/followed-story-alert")
    public ApiResponse<FollowedStoryAlertResponse> updateFollowedStoryAlert(
            @SignedInFirebaseUser SignedInUser signedInUser, @Valid @RequestBody FollowedStoryAlertRequest request) {
        return ApiResponse.of(accountFollowedArticleService.updateFollowedStoryAlert(signedInUser, request));
    }

    /** CVE 대응 상태 남기기 (확인함·조치함·해당 없음, 있으면 상태만 바꿈) */
    @PutMapping("/cve-responses/{cveId}")
    public ApiResponse<CveResponseResponse> respondToCve(@SignedInFirebaseUser SignedInUser signedInUser,
                                                         @PathVariable String cveId,
                                                         @Valid @RequestBody CveResponseRequest request) {
        return ApiResponse.of(accountCveResponseService.respond(signedInUser, cveId, request));
    }

    @DeleteMapping("/cve-responses/{cveId}")
    public ResponseEntity<Void> clearCveResponse(@SignedInFirebaseUser SignedInUser signedInUser, @PathVariable String cveId) {
        accountCveResponseService.clear(signedInUser, cveId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/cve-responses")
    public ApiResponse<CveResponseListResponse> findCveResponses(@SignedInFirebaseUser SignedInUser signedInUser) {
        return ApiResponse.of(accountCveResponseService.findAll(signedInUser));
    }

    @GetMapping("/cve-subscriptions")
    public ApiResponse<CveSubscriptionListResponse> findCveSubscriptions(@SignedInFirebaseUser SignedInUser signedInUser) {
        return ApiResponse.of(accountCveSubscriptionService.findSubscriptions(signedInUser));
    }

    @PutMapping("/cve-subscriptions/{cveId}")
    public ApiResponse<CveSubscriptionResponse> subscribeCve(@SignedInFirebaseUser SignedInUser signedInUser,
                                                             @PathVariable String cveId) {
        return ApiResponse.of(accountCveSubscriptionService.subscribe(signedInUser, cveId));
    }

    @DeleteMapping("/cve-subscriptions/{cveId}")
    public ApiResponse<CveSubscriptionResponse> unsubscribeCve(@SignedInFirebaseUser SignedInUser signedInUser,
                                                               @PathVariable String cveId) {
        return ApiResponse.of(accountCveSubscriptionService.unsubscribe(signedInUser, cveId));
    }

    @PostMapping("/read-articles")
    public ResponseEntity<Void> addReadArticles(@SignedInFirebaseUser SignedInUser signedInUser,
                                                @RequestBody(required = false) ReadArticlesRequest request) {
        accountReadArticleService.addReadArticles(signedInUser, request);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/interests")
    public ApiResponse<InterestsResponse> replaceInterests(@SignedInFirebaseUser SignedInUser signedInUser,
                                                           @Valid @RequestBody InterestsRequest request) {
        return ApiResponse.of(accountAlertSettingsService.replaceInterests(signedInUser, request));
    }

    @PutMapping("/interests/toggle")
    public ApiResponse<PushDeviceResponse> toggleInterest(@SignedInFirebaseUser SignedInUser signedInUser,
                                                          @Valid @RequestBody AccountInterestToggleRequest request) {
        return ApiResponse.of(accountAlertSettingsService.toggleInterest(signedInUser, request));
    }

    @PutMapping("/digest")
    public ApiResponse<DigestSettingsResponse> updateDigest(@SignedInFirebaseUser SignedInUser signedInUser,
                                                            @Valid @RequestBody DigestSettingsRequest request) {
        return ApiResponse.of(accountAlertSettingsService.updateDigest(signedInUser, request));
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(@SignedInFirebaseUser SignedInUser signedInUser) {
        accountDeletionService.deleteSignedInAccount(signedInUser);
        return ResponseEntity.noContent().build();
    }
}
