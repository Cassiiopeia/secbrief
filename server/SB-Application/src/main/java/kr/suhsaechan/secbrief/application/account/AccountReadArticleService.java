package kr.suhsaechan.secbrief.application.account;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountReadArticleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 계정 읽은 소식 더하기 (한 번에 50개, 앞이 최근) > 최근 500건만 남김 (없는 기사는 빠짐)
 */
@Service
@RequiredArgsConstructor
public class AccountReadArticleService {

    static final int MAXIMUM_REQUEST_ARTICLE_COUNT = 50;

    private final SignedInAccountFinder signedInAccountFinder;
    private final AccountReadArticleRepository accountReadArticleRepository;
    private final Clock clock;

    @Transactional
    public void addReadArticles(SignedInUser signedInUser, ReadArticlesRequest request) {
        List<Long> articleIds = request == null || request.articleIds() == null ? List.of()
                : request.articleIds().stream().filter(Objects::nonNull).distinct().toList();
        if (articleIds.size() > MAXIMUM_REQUEST_ARTICLE_COUNT) {
            throw new CustomException(ErrorCode.INVALID_REQUEST, "too many read article ids");
        }
        Account account = signedInAccountFinder.requireAccount(signedInUser);
        if (articleIds.isEmpty()) {
            return;
        }
        // 앞 항목일수록 늦은 시각 (1밀리초 간격)
        Instant now = clock.instant();
        Map<Long, Instant> readAtByArticleId = new LinkedHashMap<>();
        for (int index = 0; index < articleIds.size(); index++) {
            readAtByArticleId.put(articleIds.get(index), now.minusMillis(index));
        }
        accountReadArticleRepository.addAll(account.getId(), readAtByArticleId, DeviceStateMergePolicy.MAXIMUM_READ_ARTICLE_COUNT);
    }
}
