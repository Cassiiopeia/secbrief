package kr.suhsaechan.secbrief.application.reaction;

import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import kr.suhsaechan.secbrief.advisory.service.ArticleCardQueryService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.installation.InstallationIdHasher;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.reaction.ArticleLikeOwner;
import kr.suhsaechan.secbrief.member.reaction.ArticleLikeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기사 좋아요 (#127): 주인 정하기(계정 > 설치 id 해시) > 속도 제한 > 누르기·풀기(멱등) > 기사 좋아요 수
 * 좋아요는 표시·운영 참고용 (정렬에 쓰지 않음)
 */
@Service
@RequiredArgsConstructor
public class ArticleLikeService {

    // 한 번에 묻는 기사 수 상한
    static final int MAXIMUM_STATE_ARTICLE_COUNT = 50;

    private final ArticleLikeRepository articleLikeRepository;
    private final ArticleLikeRateLimiter articleLikeRateLimiter;
    private final ArticleCardQueryService articleCardQueryService;
    private final AccountRepository accountRepository;
    private final Clock clock;

    @Transactional
    public ArticleLikeResponse like(long articleId, String firebaseUid, ArticleLikeRequest request) {
        ArticleLikeOwner owner = toOwner(firebaseUid, request == null ? null : request.installationId());
        requireArticle(articleId);
        articleLikeRateLimiter.requireAllowed(owner);
        articleLikeRepository.addIfAbsent(articleId, owner, clock.instant());
        return new ArticleLikeResponse(articleId, true, articleLikeRepository.countByArticleId(articleId));
    }

    @Transactional
    public ArticleLikeResponse unlike(long articleId, String firebaseUid, ArticleLikeRequest request) {
        ArticleLikeOwner owner = toOwner(firebaseUid, request == null ? null : request.installationId());
        requireArticle(articleId);
        articleLikeRateLimiter.requireAllowed(owner);
        articleLikeRepository.remove(articleId, owner);
        return new ArticleLikeResponse(articleId, false, articleLikeRepository.countByArticleId(articleId));
    }

    /** 누른 기사 조회: 50개 넘으면 INVALID_REQUEST */
    @Transactional(readOnly = true)
    public ArticleLikeStateResponse findLikedArticles(String firebaseUid, ArticleLikeStateRequest request) {
        List<Long> articleIds = request == null || request.articleIds() == null ? List.of() : request.articleIds();
        if (articleIds.size() > MAXIMUM_STATE_ARTICLE_COUNT) {
            throw new CustomException(ErrorCode.INVALID_REQUEST, "too many article ids");
        }
        ArticleLikeOwner owner = toOwner(firebaseUid, request == null ? null : request.installationId());
        Set<Long> likedArticleIds = new HashSet<>(articleLikeRepository.findLikedArticleIds(owner, articleIds));
        return new ArticleLikeStateResponse(articleIds.stream().distinct().filter(likedArticleIds::contains).toList());
    }

    /** 기사 상세 좋아요 수 */
    @Transactional(readOnly = true)
    public long countLikes(long articleId) {
        return articleLikeRepository.countByArticleId(articleId);
    }

    // 로그인 토큰이 있고 계정이 있으면 계정, 아니면 설치 id (모양이 틀리면 INSTALLATION_ID_INVALID)
    private ArticleLikeOwner toOwner(String firebaseUid, String installationId) {
        Optional<Account> account = firebaseUid == null ? Optional.empty() : accountRepository.findByFirebaseUid(firebaseUid);
        if (account.isPresent()) {
            return ArticleLikeOwner.ofAccount(account.get().getId());
        }
        if (!InstallationIdHasher.isValidInstallationId(installationId)) {
            throw new CustomException(ErrorCode.INSTALLATION_ID_INVALID);
        }
        return ArticleLikeOwner.ofInstallation(InstallationIdHasher.toHash(installationId));
    }

    private void requireArticle(long articleId) {
        if (!articleCardQueryService.existsArticle(articleId)) {
            throw new CustomException(ErrorCode.ARTICLE_NOT_FOUND);
        }
    }
}
