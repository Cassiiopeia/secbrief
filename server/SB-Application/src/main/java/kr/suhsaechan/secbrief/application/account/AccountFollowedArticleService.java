package kr.suhsaechan.secbrief.application.account;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;
import kr.suhsaechan.secbrief.advisory.service.ArticleCardQueryService;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryQueryService;
import kr.suhsaechan.secbrief.advisory.dto.ArticleStorySummaryResponse;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountFollowedArticleRepository;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.account.FollowedArticleRow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 계정 관심 사안: 따라가기(이미 있으면 그대로, 100개면 FOLLOW_LIMIT_EXCEEDED, 없는 기사 ARTICLE_NOT_FOUND)·풀기·목록·후속 알림 켬
 */
@Service
@RequiredArgsConstructor
public class AccountFollowedArticleService {

    // 계정당 관심 사안 상한
    static final int MAXIMUM_FOLLOWED_ARTICLE_COUNT = 100;

    private final SignedInAccountFinder signedInAccountFinder;
    private final AccountFollowedArticleRepository accountFollowedArticleRepository;
    private final ArticleCardQueryService articleCardQueryService;
    private final ArticleStoryQueryService articleStoryQueryService;
    private final AccountRepository accountRepository;
    private final Clock clock;

    @Transactional
    public FollowedArticleResponse follow(SignedInUser signedInUser, long articleId) {
        long accountId = signedInAccountFinder.requireAccount(signedInUser).getId();
        // 계정 잠금 (동시 요청이 상한을 넘지 않게)
        accountRepository.lockById(accountId);
        if (!accountFollowedArticleRepository.isFollowing(accountId, articleId)) {
            if (!accountFollowedArticleRepository.existsFollowableArticle(articleId)) {
                throw new CustomException(ErrorCode.ARTICLE_NOT_FOUND);
            }
            if (accountFollowedArticleRepository.countByAccountId(accountId) >= MAXIMUM_FOLLOWED_ARTICLE_COUNT) {
                throw new CustomException(ErrorCode.FOLLOW_LIMIT_EXCEEDED);
            }
            accountFollowedArticleRepository.followIfArticleExists(accountId, articleId, clock.instant());
        }
        return toResponse(articleId, true);
    }

    @Transactional
    public FollowedArticleResponse unfollow(SignedInUser signedInUser, long articleId) {
        long accountId = signedInAccountFinder.requireAccount(signedInUser).getId();
        accountFollowedArticleRepository.delete(accountId, articleId);
        return toResponse(articleId, false);
    }

    /** 최근에 따라간 순, 열면 새 소식 표시를 비움 (응답의 새 소식 수는 비우기 전 값) */
    @Transactional
    public FollowedStoryListResponse findFollowedStories(SignedInUser signedInUser) {
        long accountId = signedInAccountFinder.requireAccount(signedInUser).getId();
        List<FollowedArticleRow> rows = accountFollowedArticleRepository.findRows(accountId);
        Map<Long, ArticleResponse> cardById = articleCardQueryService
                .findCardsInRequestOrder(rows.stream().map(FollowedArticleRow::articleId).toList()).stream()
                .collect(Collectors.toMap(ArticleResponse::id, Function.identity()));
        accountFollowedArticleRepository.markAllChecked(accountId, clock.instant());
        return new FollowedStoryListResponse(rows.stream()
                .filter(row -> cardById.containsKey(row.articleId()))
                .map(row -> toStory(row, cardById.get(row.articleId())))
                .toList());
    }

    @Transactional
    public FollowedStoryAlertResponse updateFollowedStoryAlert(SignedInUser signedInUser, FollowedStoryAlertRequest request) {
        Account account = signedInAccountFinder.requireAccount(signedInUser);
        account.updateFollowedStoryAlert(request.isEnabled());
        return new FollowedStoryAlertResponse(account.isFollowedStoryAlertEnabled());
    }

    private FollowedArticleResponse toResponse(long articleId, boolean isFollowing) {
        Long storyId = articleStoryQueryService.findSummary(articleId).map(ArticleStorySummaryResponse::id).orElse(null);
        return new FollowedArticleResponse(articleId, isFollowing, storyId);
    }

    private static FollowedStoryResponse toStory(FollowedArticleRow row, ArticleResponse card) {
        String title = card.translatedTitle() != null ? card.translatedTitle() : card.title();
        return new FollowedStoryResponse(row.articleId(), row.storyId(), title, row.articleCount(), row.newArticleCount(),
                row.lastPublishedAt(), card.publisherName());
    }
}
