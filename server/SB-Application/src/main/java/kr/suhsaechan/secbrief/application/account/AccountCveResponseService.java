package kr.suhsaechan.secbrief.application.account;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;
import kr.suhsaechan.secbrief.advisory.policy.CveIdPolicy;
import kr.suhsaechan.secbrief.advisory.service.ArticleCardQueryService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.account.AccountCveResponseRepository;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.account.CveResponseEntry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 계정 CVE 대응 기록 (#243): 상태 남기기(검증 > 상한 > 저장)·지우기·목록(기사 카드 연결)
 * 같은 CVE 에 다시 남기면 상태만 바뀜, 1000개가 차면 새 CVE 는 CVE_RESPONSE_LIMIT_EXCEEDED
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountCveResponseService {

    // 계정당 대응 기록 상한
    static final int MAXIMUM_CVE_RESPONSE_COUNT = 1000;

    private final SignedInAccountFinder signedInAccountFinder;
    private final AccountCveResponseRepository accountCveResponseRepository;
    private final AccountRepository accountRepository;
    private final ArticleCardQueryService articleCardQueryService;
    private final Clock clock;

    @Transactional
    public CveResponseResponse respond(SignedInUser signedInUser, String rawCveId, CveResponseRequest request) {
        String cveId = requireCveId(rawCveId);
        long accountId = signedInAccountFinder.requireAccount(signedInUser).getId();
        // 계정 잠금 (동시 요청이 상한을 넘지 않게)
        accountRepository.lockById(accountId);
        if (!accountCveResponseRepository.exists(accountId, cveId)
                && accountCveResponseRepository.countByAccountId(accountId) >= MAXIMUM_CVE_RESPONSE_COUNT) {
            throw new CustomException(ErrorCode.CVE_RESPONSE_LIMIT_EXCEEDED);
        }
        Instant changedAt = clock.instant();
        accountCveResponseRepository.upsert(accountId, cveId, request.status(), changedAt);
        log.info("[cve response] saved : cveId={}, status={}", cveId, request.status());
        return new CveResponseResponse(cveId, request.status(), changedAt);
    }

    /** 지우기: 기록이 없어도 성공 */
    @Transactional
    public void clear(SignedInUser signedInUser, String rawCveId) {
        String cveId = requireCveId(rawCveId);
        accountCveResponseRepository.delete(signedInAccountFinder.requireAccount(signedInUser).getId(), cveId);
    }

    /** 최근 바꾼 순 목록 (기사를 못 찾는 CVE 도 목록에 남음) */
    @Transactional(readOnly = true)
    public CveResponseListResponse findAll(SignedInUser signedInUser) {
        long accountId = signedInAccountFinder.requireAccount(signedInUser).getId();
        List<CveResponseEntry> entries = accountCveResponseRepository.findRecent(accountId, MAXIMUM_CVE_RESPONSE_COUNT);
        Map<Long, ArticleResponse> cardById = articleCardQueryService.findCardsInRequestOrder(
                        entries.stream().map(CveResponseEntry::latestArticleId).filter(articleId -> articleId != null).toList())
                .stream().collect(Collectors.toMap(ArticleResponse::id, Function.identity()));
        return new CveResponseListResponse(entries.stream().map(entry -> toItem(entry, cardById)).toList());
    }

    private static CveResponseItemResponse toItem(CveResponseEntry entry, Map<Long, ArticleResponse> cardById) {
        ArticleResponse card = entry.latestArticleId() == null ? null : cardById.get(entry.latestArticleId());
        if (card == null) {
            return new CveResponseItemResponse(entry.cveId(), entry.status(), entry.updatedAt(), null, null, null);
        }
        String title = card.translatedTitle() != null ? card.translatedTitle() : card.title();
        return new CveResponseItemResponse(entry.cveId(), entry.status(), entry.updatedAt(), card.id(), title,
                card.publisherName());
    }

    private static String requireCveId(String rawCveId) {
        return CveIdPolicy.normalize(rawCveId).orElseThrow(() -> new CustomException(ErrorCode.INVALID_CVE_ID));
    }
}
