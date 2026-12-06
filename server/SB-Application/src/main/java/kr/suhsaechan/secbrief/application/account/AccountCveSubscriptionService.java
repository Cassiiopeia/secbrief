package kr.suhsaechan.secbrief.application.account;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;
import kr.suhsaechan.secbrief.advisory.policy.CveIdPolicy;
import kr.suhsaechan.secbrief.advisory.service.ArticleCardQueryService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.account.AccountCveSubscriptionRepository;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.account.CveSubscriptionRow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 계정 CVE 변경 알림 구독: 켜기(이미 있으면 그대로, 번호 형식 CVE_ID_INVALID, 기사 없음 CVE_NOT_FOUND, 100개면 CVE_SUBSCRIPTION_LIMIT_EXCEEDED)·끄기·목록
 */
@Service
@RequiredArgsConstructor
public class AccountCveSubscriptionService {

    // 계정당 구독 상한
    static final int MAXIMUM_SUBSCRIBED_CVE_COUNT = 100;

    private final SignedInAccountFinder signedInAccountFinder;
    private final AccountCveSubscriptionRepository accountCveSubscriptionRepository;
    private final ArticleCardQueryService articleCardQueryService;
    private final AccountRepository accountRepository;
    private final Clock clock;

    @Transactional
    public CveSubscriptionResponse subscribe(SignedInUser signedInUser, String rawCveId) {
        String cveId = requireCveId(rawCveId);
        long accountId = signedInAccountFinder.requireAccount(signedInUser).getId();
        // 계정 잠금 (동시 요청이 상한을 넘지 않게)
        accountRepository.lockById(accountId);
        if (!accountCveSubscriptionRepository.isSubscribed(accountId, cveId)) {
            if (!accountCveSubscriptionRepository.existsArticle(cveId)) {
                throw new CustomException(ErrorCode.CVE_NOT_FOUND);
            }
            if (accountCveSubscriptionRepository.countByAccountId(accountId) >= MAXIMUM_SUBSCRIBED_CVE_COUNT) {
                throw new CustomException(ErrorCode.CVE_SUBSCRIPTION_LIMIT_EXCEEDED);
            }
            accountCveSubscriptionRepository.subscribeIfArticleExists(accountId, cveId, clock.instant());
        }
        return toResponse(cveId, true);
    }

    @Transactional
    public CveSubscriptionResponse unsubscribe(SignedInUser signedInUser, String rawCveId) {
        String cveId = requireCveId(rawCveId);
        long accountId = signedInAccountFinder.requireAccount(signedInUser).getId();
        accountCveSubscriptionRepository.delete(accountId, cveId);
        return toResponse(cveId, false);
    }

    /** 최근에 구독한 순 */
    @Transactional(readOnly = true)
    public CveSubscriptionListResponse findSubscriptions(SignedInUser signedInUser) {
        long accountId = signedInAccountFinder.requireAccount(signedInUser).getId();
        List<CveSubscriptionRow> rows = accountCveSubscriptionRepository.findRows(accountId);
        Map<Long, ArticleResponse> cardById = articleCardQueryService
                .findCardsInRequestOrder(rows.stream().map(CveSubscriptionRow::articleId).toList()).stream()
                .collect(Collectors.toMap(ArticleResponse::id, Function.identity()));
        return new CveSubscriptionListResponse(rows.stream()
                .filter(row -> cardById.containsKey(row.articleId()))
                .map(row -> toItem(row, cardById.get(row.articleId())))
                .toList());
    }

    private static String requireCveId(String rawCveId) {
        return CveIdPolicy.normalize(rawCveId).orElseThrow(() -> new CustomException(ErrorCode.CVE_ID_INVALID));
    }

    private CveSubscriptionResponse toResponse(String cveId, boolean isSubscribed) {
        long articleId = accountCveSubscriptionRepository.findArticleId(cveId);
        return new CveSubscriptionResponse(cveId, articleId, isSubscribed);
    }

    private static CveSubscriptionItemResponse toItem(CveSubscriptionRow row, ArticleResponse card) {
        String title = card.translatedTitle() != null ? card.translatedTitle() : card.title();
        return new CveSubscriptionItemResponse(row.cveId(), row.articleId(), title, card.publisherName(), row.subscribedAt(),
                row.lastChangedAt());
    }
}
