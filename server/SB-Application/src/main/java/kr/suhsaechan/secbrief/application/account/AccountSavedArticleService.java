package kr.suhsaechan.secbrief.application.account;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;
import kr.suhsaechan.secbrief.advisory.service.ArticleCardQueryService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountSavedArticleRepository;
import kr.suhsaechan.secbrief.member.account.SavedArticleEntry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 계정 저장한 소식: 저장(이미 있으면 그대로, 300개면 SAVED_ARTICLE_LIMIT_EXCEEDED, 없는 기사 ARTICLE_NOT_FOUND)·풀기·카드 목록
 */
@Service
@RequiredArgsConstructor
public class AccountSavedArticleService {

    private final SignedInAccountFinder signedInAccountFinder;
    private final AccountSavedArticleRepository accountSavedArticleRepository;
    private final ArticleCardQueryService articleCardQueryService;
    private final Clock clock;

    @Transactional
    public SavedArticleResponse saveArticle(SignedInUser signedInUser, long articleId) {
        Account account = signedInAccountFinder.requireAccount(signedInUser);
        Optional<Instant> existingSavedAt = accountSavedArticleRepository.findSavedAt(account.getId(), articleId);
        if (existingSavedAt.isPresent()) {
            return new SavedArticleResponse(articleId, existingSavedAt.get());
        }
        if (accountSavedArticleRepository.countByAccountId(account.getId()) >= DeviceStateMergePolicy.MAXIMUM_SAVED_ARTICLE_COUNT) {
            throw new CustomException(ErrorCode.SAVED_ARTICLE_LIMIT_EXCEEDED);
        }
        Instant savedAt = accountSavedArticleRepository.saveIfAbsent(account.getId(), articleId, clock.instant())
                .orElseThrow(() -> new CustomException(ErrorCode.ARTICLE_NOT_FOUND));
        return new SavedArticleResponse(articleId, savedAt);
    }

    @Transactional
    public void unsaveArticle(SignedInUser signedInUser, long articleId) {
        Account account = signedInAccountFinder.requireAccount(signedInUser);
        accountSavedArticleRepository.delete(account.getId(), articleId);
    }

    /** 최신 저장순 카드 (철회된 기사는 빠짐) */
    @Transactional(readOnly = true)
    public SavedArticleCardListResponse findSavedArticles(SignedInUser signedInUser) {
        Account account = signedInAccountFinder.requireAccount(signedInUser);
        List<SavedArticleEntry> savedArticles = accountSavedArticleRepository.findRecent(account.getId(),
                DeviceStateMergePolicy.MAXIMUM_SAVED_ARTICLE_COUNT);
        Map<Long, ArticleResponse> cardById = articleCardQueryService.findCardsInRequestOrder(
                        savedArticles.stream().map(SavedArticleEntry::articleId).toList()).stream()
                .collect(Collectors.toMap(ArticleResponse::id, Function.identity()));
        return new SavedArticleCardListResponse(savedArticles.stream()
                .filter(savedArticle -> cardById.containsKey(savedArticle.articleId()))
                .map(savedArticle -> new SavedArticleCardResponse(savedArticle.savedAt(), cardById.get(savedArticle.articleId())))
                .toList());
    }
}
