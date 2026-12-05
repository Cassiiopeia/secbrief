package kr.suhsaechan.secbrief.application.account;

import java.util.Set;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountReadArticleRepository;
import kr.suhsaechan.secbrief.member.account.AccountSavedArticleRepository;
import kr.suhsaechan.secbrief.member.dto.DigestSettingsResponse;
import kr.suhsaechan.secbrief.member.dto.InterestsResponse;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 계정 상태 읽기: 관심 기술(지금 카탈로그에 있는 code 만, 글자순) + 받는 방식 + 저장 최근 300 + 읽음 최근 500
 */
@Component
@RequiredArgsConstructor
public class AccountStateReader {

    private final AccountSavedArticleRepository accountSavedArticleRepository;
    private final AccountReadArticleRepository accountReadArticleRepository;
    private final TagCatalogProvider tagCatalogProvider;

    public AccountStateResponse readState(Account account) {
        return new AccountStateResponse(
                InterestsResponse.from(toKnownInterests(account.getAlertInterests())),
                new DigestSettingsResponse(account.getAlertDeliveryMode(), account.getDigestTime()),
                accountSavedArticleRepository.findRecent(account.getId(), DeviceStateMergePolicy.MAXIMUM_SAVED_ARTICLE_COUNT)
                        .stream().map(SavedArticleResponse::from).toList(),
                accountReadArticleRepository.findRecentArticleIds(account.getId(),
                        DeviceStateMergePolicy.MAXIMUM_READ_ARTICLE_COUNT));
    }

    /** 관심 기술 > 지금 카탈로그에 있는 code 만 (지운·숨긴 항목은 빠짐) */
    public AlertInterests toKnownInterests(AlertInterests interests) {
        TagCatalog catalog = tagCatalogProvider.getCatalog();
        return new AlertInterests(filterKnown(interests.productCodes(), CatalogTagKind.PRODUCT, catalog),
                filterKnown(interests.fieldCodes(), CatalogTagKind.FIELD, catalog),
                filterKnown(interests.ecosystemCodes(), CatalogTagKind.ECOSYSTEM, catalog));
    }

    private static Set<String> filterKnown(Set<String> codes, CatalogTagKind kind, TagCatalog catalog) {
        return codes.stream().filter(code -> catalog.hasCode(kind, code)).collect(Collectors.toSet());
    }
}
