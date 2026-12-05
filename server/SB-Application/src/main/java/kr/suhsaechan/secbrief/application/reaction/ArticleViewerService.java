package kr.suhsaechan.secbrief.application.reaction;

import kr.suhsaechan.secbrief.advisory.dto.ArticleViewerResponse;
import kr.suhsaechan.secbrief.application.account.SignedInAccountFinder;
import kr.suhsaechan.secbrief.application.account.SignedInUser;
import kr.suhsaechan.secbrief.member.account.AccountFollowedArticleRepository;
import kr.suhsaechan.secbrief.member.account.AccountSavedArticleRepository;
import kr.suhsaechan.secbrief.member.reaction.ArticleLikeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기사 상세를 보는 계정의 저장·좋아요·관심 상태 (로그아웃·계정 없음은 null)
 */
@Service
@RequiredArgsConstructor
public class ArticleViewerService {

    private final SignedInAccountFinder signedInAccountFinder;
    private final AccountSavedArticleRepository accountSavedArticleRepository;
    private final ArticleLikeRepository articleLikeRepository;
    private final AccountFollowedArticleRepository accountFollowedArticleRepository;

    @Transactional(readOnly = true)
    public ArticleViewerResponse findViewer(long articleId, SignedInUser signedInUser) {
        Long accountId = signedInAccountFinder.findAccountId(signedInUser);
        if (accountId == null) {
            return null;
        }
        return new ArticleViewerResponse(accountSavedArticleRepository.findSavedAt(accountId, articleId).isPresent(),
                articleLikeRepository.isLikedBy(articleId, accountId),
                accountFollowedArticleRepository.isFollowing(accountId, articleId));
    }
}
