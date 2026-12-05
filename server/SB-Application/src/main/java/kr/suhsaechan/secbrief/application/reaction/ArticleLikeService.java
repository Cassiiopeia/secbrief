package kr.suhsaechan.secbrief.application.reaction;

import java.time.Clock;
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
