package kr.suhsaechan.secbrief.application.account;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.installation.InstallationIdHasher;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountReadArticleRepository;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.account.AccountSavedArticleRepository;
import kr.suhsaechan.secbrief.member.account.SavedArticleEntry;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;
import kr.suhsaechan.secbrief.member.reaction.ArticleLikeRepository;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 로그인 1번 (한 트랜잭션): 계정 찾기·만들기 > 계정 상태 + 기기 상태 합치기(DeviceStateMergePolicy) > 저장
 * > 설치 id 좋아요를 계정으로 옮김 > 푸시 기기 연결 > 합친 상태 (없는 기사·카탈로그에 없는 code 는 빠진 값)
 * 같은 uid 가 동시에 처음 들어오면 유일 제약 위반 > 한 번 다시 (두 번째는 있는 계정에 합침)
 */
@Slf4j
@Service
public class AccountSignInService {

    private final AccountRepository accountRepository;
    private final AccountSavedArticleRepository accountSavedArticleRepository;
    private final AccountReadArticleRepository accountReadArticleRepository;
    private final ArticleLikeRepository articleLikeRepository;
    private final PushDeviceRepository pushDeviceRepository;
    private final AccountStateReader accountStateReader;
    private final ApiUsageCounter apiUsageCounter;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;

    public AccountSignInService(AccountRepository accountRepository,
                                AccountSavedArticleRepository accountSavedArticleRepository,
                                AccountReadArticleRepository accountReadArticleRepository,
                                ArticleLikeRepository articleLikeRepository, PushDeviceRepository pushDeviceRepository,
                                AccountStateReader accountStateReader, ApiUsageCounter apiUsageCounter, Clock clock,
                                PlatformTransactionManager transactionManager) {
        this.accountRepository = accountRepository;
        this.accountSavedArticleRepository = accountSavedArticleRepository;
        this.accountReadArticleRepository = accountReadArticleRepository;
        this.articleLikeRepository = articleLikeRepository;
        this.pushDeviceRepository = pushDeviceRepository;
        this.accountStateReader = accountStateReader;
        this.apiUsageCounter = apiUsageCounter;
        this.clock = clock;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public AccountSignInResponse signIn(SignedInUser signedInUser, AccountSignInRequest request) {
        requireValidInstallationId(request.installationId());
        AccountSignInResponse response;
        try {
            response = transactionTemplate.execute(status -> signInWithinTransaction(signedInUser, request));
        } catch (DataIntegrityViolationException exception) {
            response = transactionTemplate.execute(status -> signInWithinTransaction(signedInUser, request));
        }
        apiUsageCounter.increment(response.account().isNewAccount() ? ApiUsageGroup.ACCOUNT_SIGN_UP : ApiUsageGroup.ACCOUNT_SIGN_IN);
        return response;
    }

    private AccountSignInResponse signInWithinTransaction(SignedInUser signedInUser, AccountSignInRequest request) {
        Instant now = clock.instant();
        // 계정 찾기·만들기
        Optional<Account> existingAccount = accountRepository.findByFirebaseUid(signedInUser.firebaseUid());
        boolean isNewAccount = existingAccount.isEmpty();
        Account account = existingAccount.orElseGet(() -> accountRepository.saveAndFlush(
                Account.create(signedInUser.firebaseUid(), signedInUser.provider(), now)));
        account.markSignedIn(signedInUser.provider(), now);

        // 합치기 > 저장 (관심 기술은 카탈로그에 있는 code 만, 저장·읽음은 있는 기사만)
        RetentionDataState mergedState = DeviceStateMergePolicy.merge(isNewAccount, toAccountState(account),
                toDeviceState(request.deviceState(), now));
        account.updateInterests(accountStateReader.toKnownInterests(mergedState.interests()));
        account.updateDigestSettings(mergedState.deliverySettings().deliveryMode(), mergedState.deliverySettings().digestTime());
        accountSavedArticleRepository.replaceAll(account.getId(), mergedState.savedArticles());
        accountReadArticleRepository.replaceAll(account.getId(), mergedState.readArticleIds(), now);

        // 이 설치의 좋아요 > 계정, 이 기기 푸시 > 계정
        int movedLikeCount = request.installationId() == null ? 0
                : articleLikeRepository.moveInstallationLikesToAccount(InstallationIdHasher.toHash(request.installationId()),
                        account.getId());
        boolean isPushDeviceLinked = request.pushToken() != null && pushDeviceRepository.findByPushToken(request.pushToken())
                .map(pushDevice -> {
                    pushDevice.linkAccount(account.getId());
                    return true;
                }).orElse(false);
        accountRepository.flush();
        log.info("[account sign in] signed in : accountId={}, provider={}, isNewAccount={}, saved={}, read={}, movedLikes={}, isPushDeviceLinked={}",
                account.getId(), signedInUser.provider(), isNewAccount, mergedState.savedArticles().size(),
                mergedState.readArticleIds().size(), movedLikeCount, isPushDeviceLinked);
        return new AccountSignInResponse(new SignedInAccountResponse(account.getId(), signedInUser.provider(), isNewAccount),
                accountStateReader.readState(account));
    }

    private RetentionDataState toAccountState(Account account) {
        return new RetentionDataState(account.getAlertInterests(),
                new DeliverySettings(account.getAlertDeliveryMode(), account.getDigestTime()),
                accountSavedArticleRepository.findRecent(account.getId(), DeviceStateMergePolicy.MAXIMUM_SAVED_ARTICLE_COUNT),
                accountReadArticleRepository.findRecentArticleIds(account.getId(), DeviceStateMergePolicy.MAXIMUM_READ_ARTICLE_COUNT));
    }

    // 기기 상태 > 합치기 단위 (번호 없는 항목은 버림, 저장 시각이 없으면 지금)
    private static RetentionDataState toDeviceState(DeviceStateRequest deviceState, Instant now) {
        if (deviceState == null) {
            return new RetentionDataState(AlertInterests.none(), null, List.of(), List.of());
        }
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

    // 설치 id 는 선택: 있으면 모양 확인 (좋아요 옮기기에 씀)
    private static void requireValidInstallationId(String installationId) {
        if (installationId != null && !InstallationIdHasher.isValidInstallationId(installationId)) {
            throw new CustomException(ErrorCode.INSTALLATION_ID_INVALID);
        }
    }
}
