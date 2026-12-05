package kr.suhsaechan.secbrief.application.reaction;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;
import kr.suhsaechan.secbrief.member.reaction.LikedArticleEntry;
import kr.suhsaechan.secbrief.application.account.SignedInAccountFinder;
import kr.suhsaechan.secbrief.application.account.SignedInUser;
import kr.suhsaechan.secbrief.advisory.service.ArticleCardQueryService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.reaction.ArticleLikeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기사 좋아요 (로그인 필수): 계정 찾기 > 속도 제한 > 누르기·풀기(멱등) > 기사 좋아요 수
 * 좋아요는 표시·운영 참고용 (정렬에 쓰지 않음)
 */
@Service
@RequiredArgsConstructor
public class ArticleLikeService {

    // 좋아요 목록 1쪽 크기
    static final int LIKED_PAGE_SIZE = 20;

    private final ArticleLikeRepository articleLikeRepository;
    private final ArticleLikeRateLimiter articleLikeRateLimiter;
    private final ArticleCardQueryService articleCardQueryService;
    private final SignedInAccountFinder signedInAccountFinder;
    private final Clock clock;

    @Transactional
    public ArticleLikeResponse like(long articleId, SignedInUser signedInUser) {
        long accountId = requireLikingAccountId(articleId, signedInUser);
        articleLikeRepository.addIfAbsent(articleId, accountId, clock.instant());
        return new ArticleLikeResponse(articleId, true, articleLikeRepository.countByArticleId(articleId));
    }

    @Transactional
    public ArticleLikeResponse unlike(long articleId, SignedInUser signedInUser) {
        long accountId = requireLikingAccountId(articleId, signedInUser);
        articleLikeRepository.remove(articleId, accountId);
        return new ArticleLikeResponse(articleId, false, articleLikeRepository.countByArticleId(articleId));
    }

    /** 내가 좋아요한 소식 1쪽 (철회된 기사는 빠짐) */
    @Transactional(readOnly = true)
    public LikedArticleListResponse findLikedArticles(SignedInUser signedInUser, String cursor) {
        long accountId = signedInAccountFinder.requireAccount(signedInUser).getId();
        LikedArticleCursor before = cursor == null || cursor.isBlank() ? null : LikedArticleCursor.parse(cursor);
        // 1건 더 읽어 다음 쪽 판정
        List<LikedArticleEntry> entries = articleLikeRepository.findRecentByAccountId(accountId,
                before == null ? null : before.likedAt(), before == null ? null : before.articleId(), LIKED_PAGE_SIZE + 1);
        List<LikedArticleEntry> pageEntries = entries.subList(0, Math.min(entries.size(), LIKED_PAGE_SIZE));
        Map<Long, ArticleResponse> cardById = articleCardQueryService
                .findCardsInRequestOrder(pageEntries.stream().map(LikedArticleEntry::articleId).toList()).stream()
                .collect(Collectors.toMap(ArticleResponse::id, Function.identity()));
        return new LikedArticleListResponse(pageEntries.stream()
                .filter(entry -> cardById.containsKey(entry.articleId()))
                .map(entry -> new LikedArticleCardResponse(entry.likedAt(), cardById.get(entry.articleId())))
                .toList(),
                entries.size() > LIKED_PAGE_SIZE ? LikedArticleCursor.after(pageEntries.get(pageEntries.size() - 1)).toText() : null);
    }

    /** 기사 상세 좋아요 수 */
    @Transactional(readOnly = true)
    public long countLikes(long articleId) {
        return articleLikeRepository.countByArticleId(articleId);
    }

    // 계정 > 기사 확인 > 속도 제한
    private long requireLikingAccountId(long articleId, SignedInUser signedInUser) {
        long accountId = signedInAccountFinder.requireAccount(signedInUser).getId();
        if (!articleCardQueryService.existsArticle(articleId)) {
            throw new CustomException(ErrorCode.ARTICLE_NOT_FOUND);
        }
        articleLikeRateLimiter.requireAllowed(accountId);
        return accountId;
    }
}
