package kr.suhsaechan.secbrief.application.account;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountReadArticleRepository;
import kr.suhsaechan.secbrief.member.account.AccountSavedArticleRepository;
import kr.suhsaechan.secbrief.member.account.SavedArticleEntry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기기 값 > 계정 옮기기 (사용자가 동의한 때): 합치기(DeviceStateMergePolicy) > 저장 > 응답했음 표시
 * 옮기지 않기는 값 없이 불러 응답만 표시. 관심 기술은 카탈로그에 있는 code 만, 저장·읽음은 있는 기사만
 */
@Service
@RequiredArgsConstructor
public class AccountDeviceStateMergeService {

    private final SignedInAccountFinder signedInAccountFinder;
    private final AccountSavedArticleRepository accountSavedArticleRepository;
    private final AccountReadArticleRepository accountReadArticleRepository;
    private final AccountStateReader accountStateReader;
    private final Clock clock;

    /** deviceState 가 null 이면 옮기지 않기 > 지금 계정 상태 */
    @Transactional
    public AccountStateResponse answer(SignedInUser signedInUser, DeviceStateRequest deviceState) {
        Account account = signedInAccountFinder.requireAccount(signedInUser);
        answer(account, deviceState, clock.instant());
        return accountStateReader.readState(account);
    }

    /** 부르는 쪽 트랜잭션 안에서 */
    void answer(Account account, DeviceStateRequest deviceState, Instant now) {
        if (deviceState != null) {
            merge(account, deviceState, now);
        }
        account.markDeviceStateMergeAnswered();
    }

    private void merge(Account account, DeviceStateRequest deviceState, Instant now) {
        RetentionDataState accountState = toAccountState(account);
        // 빈 계정에 처음 옮길 때만 받는 방식을 기기 값으로
        boolean isEmptyAccount = !account.isDeviceStateMergeAnswered() && accountState.interests().equals(AlertInterests.none())
                && accountState.savedArticles().isEmpty() && accountState.readArticleIds().isEmpty();
        RetentionDataState mergedState = DeviceStateMergePolicy.merge(isEmptyAccount, accountState, toDeviceState(deviceState, now));
        account.updateInterests(accountStateReader.toKnownInterests(mergedState.interests()));
        account.updateDigestSettings(mergedState.deliverySettings().deliveryMode(), mergedState.deliverySettings().digestTime());
        accountSavedArticleRepository.replaceAll(account.getId(), mergedState.savedArticles());
        accountReadArticleRepository.replaceAll(account.getId(), mergedState.readArticleIds(), now);
    }

    private RetentionDataState toAccountState(Account account) {
        return new RetentionDataState(account.getAlertInterests(),
                new DeliverySettings(account.getAlertDeliveryMode(), account.getDigestTime()),
                accountSavedArticleRepository.findRecent(account.getId(), DeviceStateMergePolicy.MAXIMUM_SAVED_ARTICLE_COUNT),
                accountReadArticleRepository.findRecentArticleIds(account.getId(), DeviceStateMergePolicy.MAXIMUM_READ_ARTICLE_COUNT));
    }

    // 기기 상태 > 합치기 단위 (번호 없는 항목은 버림, 저장 시각이 없으면 지금)
    private static RetentionDataState toDeviceState(DeviceStateRequest deviceState, Instant now) {
        AlertInterests interests = deviceState.interests() == null ? AlertInterests.none() : deviceState.interests().toAlertInterests();
        DeliverySettings deliverySettings = deviceState.digest() == null ? null
                : new DeliverySettings(deviceState.digest().deliveryMode(), deviceState.digest().digestTime());
        List<SavedArticleEntry> savedArticles = deviceState.savedArticles() == null ? List.of()
                : deviceState.savedArticles().stream()
                .filter(savedArticle -> savedArticle != null && savedArticle.articleId() != null)
                .map(savedArticle -> new SavedArticleEntry(savedArticle.articleId(),
                        savedArticle.savedAt() == null ? now : savedArticle.savedAt()))
                .toList();
        List<Long> readArticleIds = deviceState.readArticleIds() == null ? List.of()
                : deviceState.readArticleIds().stream().filter(Objects::nonNull).toList();
        return new RetentionDataState(interests, deliverySettings, savedArticles, readArticleIds);
    }
}
