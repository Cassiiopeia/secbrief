package kr.suhsaechan.secbrief.application.account;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.common.crypto.RandomSecret;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 로그인 1번 (한 트랜잭션): 계정 찾기·만들기 > 기기 값 옮기기(보낸 경우만) > 푸시 기기 연결 > 계정 상태
 * 같은 uid 가 동시에 처음 들어오면 유일 제약 위반 > 한 번 다시 (두 번째는 있는 계정)
 */
@Slf4j
@Service
public class AccountSignInService {

    private final AccountRepository accountRepository;
    private final PushDeviceRepository pushDeviceRepository;
    private final AccountDeviceStateMergeService accountDeviceStateMergeService;
    private final AccountStateReader accountStateReader;
    private final ApiUsageCounter apiUsageCounter;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;

    public AccountSignInService(AccountRepository accountRepository, PushDeviceRepository pushDeviceRepository,
                                AccountDeviceStateMergeService accountDeviceStateMergeService,
                                AccountStateReader accountStateReader, ApiUsageCounter apiUsageCounter, Clock clock,
                                PlatformTransactionManager transactionManager) {
        this.accountRepository = accountRepository;
        this.pushDeviceRepository = pushDeviceRepository;
        this.accountDeviceStateMergeService = accountDeviceStateMergeService;
        this.accountStateReader = accountStateReader;
        this.apiUsageCounter = apiUsageCounter;
        this.clock = clock;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public AccountSignInResponse signIn(SignedInUser signedInUser, AccountSignInRequest request) {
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
        account.markSignedIn(signedInUser.provider(), signedInUser.profileImageUrl(), now);

        // 기기 값을 함께 보낸 경우만 옮기기
        if (request.deviceState() != null) {
            accountDeviceStateMergeService.answer(account, request.deviceState(), now);
        }

        // 이 기기 푸시 > 계정 (다른 계정에 연결된 기기는 그대로: 토큰만으로 가져오지 못하게, 그 계정의 연결 해제 뒤에만)
        Optional<String> issuedUnlinkKey = request.pushToken() == null ? Optional.empty()
                : pushDeviceRepository.findForUpdateByPushToken(request.pushToken())
                        .filter(pushDevice -> pushDevice.isLinkableTo(account.getId()))
                        .map(pushDevice -> linkWithNewUnlinkKey(pushDevice, account.getId()));
        accountRepository.flush();
        log.info("[account sign in] signed in : accountId={}, provider={}, isNewAccount={}, hasDeviceState={}, isPushDeviceLinked={}",
                account.getId(), signedInUser.provider(), isNewAccount, request.deviceState() != null, issuedUnlinkKey.isPresent());
        return new AccountSignInResponse(new SignedInAccountResponse(account.getId(), signedInUser.provider(), isNewAccount,
                account.isDeviceStateMergeAnswered()), accountStateReader.readState(account), issuedUnlinkKey.orElse(null));
    }

    // 기기 > 계정 연결 + 새 해제 키 (서버는 해시만)
    private static String linkWithNewUnlinkKey(PushDevice pushDevice, long accountId) {
        String unlinkKey = RandomSecret.generate();
        pushDevice.linkAccount(accountId);
        pushDevice.replaceUnlinkKeyHash(RandomSecret.toSha256Hex(unlinkKey));
        return unlinkKey;
    }
}
