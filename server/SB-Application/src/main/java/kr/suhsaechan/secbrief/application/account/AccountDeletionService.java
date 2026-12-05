package kr.suhsaechan.secbrief.application.account;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 계정 삭제 3경로: 앱(로그인 사용자), 관리자(이메일 요청, 감사 기록), 장기 미사용(2년)
 * 순서: DB 삭제(계정·관심 기술·저장·읽음·좋아요 연쇄, 연결 기기는 연결만 끊음) > 커밋 > 공급자 정리(Firebase 사용자 삭제 등)
 * 장기 미사용: 500건씩 트랜잭션 1개, DB advisory lock 으로 서버 1대만 (Blue-Green 전환 중 2대)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountDeletionService {

    // 장기 미사용 삭제 1트랜잭션 최대 계정 수
    static final int INACTIVE_DELETION_BATCH_SIZE = 500;
    // 장기 미사용 삭제 advisory lock 번호 (이 작업 전용)
    static final long INACTIVE_DELETION_LOCK_KEY = 127_000_001L;

    private final AccountRepository accountRepository;
    private final PushDeviceRepository pushDeviceRepository;
    private final AdminAuditService adminAuditService;
    private final ApiUsageCounter apiUsageCounter;
    private final ProviderAccountCleanupService providerAccountCleanupService;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    /** 앱 삭제: 계정이 없어도 성공 (Firebase 사용자만 남은 경우) > 계정을 지웠는지 */
    public boolean deleteSignedInAccount(SignedInUser signedInUser) {
        boolean isAccountDeleted = Boolean.TRUE.equals(transactionTemplate.execute(status -> {
            Optional<Account> account = accountRepository.findByFirebaseUid(signedInUser.firebaseUid());
            account.ifPresent(foundAccount -> deleteAccount(foundAccount, "app"));
            return account.isPresent();
        }));
        cleanUpProvider(signedInUser.firebaseUid());
        return isAccountDeleted;
    }

    /** 관리자 삭제 (이메일 요청): 없는 번호 ACCOUNT_NOT_FOUND */
    public AdminAccountDeletionResult deleteByAdmin(long accountId, String adminUsername, String reason) {
        String firebaseUid = transactionTemplate.execute(status -> {
            Account account = accountRepository.findById(accountId)
                    .orElseThrow(() -> new CustomException(ErrorCode.ACCOUNT_NOT_FOUND));
            String deletedUid = account.getFirebaseUid();
            deleteAccount(account, "admin");
            adminAuditService.record(adminUsername, AdminAuditAction.ACCOUNT_DELETE, String.valueOf(accountId),
                    reason == null || reason.isBlank() ? null : reason.strip());
            return deletedUid;
        });
        return new AdminAccountDeletionResult(firebaseUid, cleanUpProvider(firebaseUid));
    }

    /** 장기 미사용 삭제: 마지막 접속 2년 지난 계정 > 지운 수 (다른 서버가 지우는 중이면 0) */
    public int deleteInactiveAccounts() {
        Instant deletionCutoff = InactiveAccountPolicy.toDeletionCutoff(clock.instant());
        int deletedCount = 0;
        List<String> batchFirebaseUids;
        do {
            batchFirebaseUids = transactionTemplate.execute(status -> deleteInactiveBatch(deletionCutoff));
            batchFirebaseUids.forEach(this::cleanUpProvider);
            deletedCount += batchFirebaseUids.size();
        } while (batchFirebaseUids.size() == INACTIVE_DELETION_BATCH_SIZE);
        if (deletedCount > 0) {
            log.info("[account cleanup] deleted inactive accounts : count={}", deletedCount);
        }
        return deletedCount;
    }

    // lock > 대상 행 잠금 > 계정·연결 기기 한 번에 읽기 > 기기에 값 넘기기 > 일괄 삭제 > 지운 uid
    private List<String> deleteInactiveBatch(Instant deletionCutoff) {
        if (!accountRepository.tryAcquireTransactionLock(INACTIVE_DELETION_LOCK_KEY)) {
            log.info("[account cleanup] skipped : another server is deleting");
            return List.of();
        }
        List<Long> accountIds = accountRepository.lockIdsByLastSeenAtBefore(deletionCutoff, INACTIVE_DELETION_BATCH_SIZE);
        if (accountIds.isEmpty()) {
            return List.of();
        }
        List<Account> inactiveAccounts = accountRepository.findAllWithInterestsByIdIn(accountIds);
        Map<Long, List<PushDevice>> devicesByAccountId = pushDeviceRepository.findAllWithInterestsByAccountIdIn(accountIds)
                .stream().collect(Collectors.groupingBy(PushDevice::getAccountId));
        inactiveAccounts.forEach(account -> handOverToDevices(account, devicesByAccountId.getOrDefault(account.getId(), List.of())));
        pushDeviceRepository.flush();
        List<String> firebaseUids = inactiveAccounts.stream().map(Account::getFirebaseUid).toList();
        int deletedRowCount = accountRepository.deleteInactiveByIdIn(accountIds, deletionCutoff);
        log.info("[account cleanup] deleted batch : targets={}, deletedRows={}", accountIds.size(), deletedRowCount);
        inactiveAccounts.forEach(account -> apiUsageCounter.increment(ApiUsageGroup.ACCOUNT_DELETE));
        return firebaseUids;
    }

    // 계정 1개 공급자 정리: 예외가 나도 다음 계정은 계속 > 못 끝낸 일은 기록 > Firebase 사용자를 지웠는지
    private boolean cleanUpProvider(String firebaseUid) {
        try {
            return providerAccountCleanupService.cleanUp(firebaseUid);
        } catch (RuntimeException exception) {
            log.error("[account delete] provider cleanup aborted : cause={}", exception.getClass().getSimpleName());
            recordUnfinishedCleanup(firebaseUid);
            return false;
        }
    }

    private void recordUnfinishedCleanup(String firebaseUid) {
        try {
            providerAccountCleanupService.recordUnfinished(firebaseUid);
        } catch (RuntimeException exception) {
            log.error("[account delete] provider cleanup not recorded : cause={}", exception.getClass().getSimpleName());
        }
    }

    // 계정 1개 삭제 (앱·관리자): 연결 기기에 값 넘기기 > 계정 삭제 (관심 기술은 JPA, 저장·읽음·좋아요는 DB 연쇄)
    private void deleteAccount(Account account, String deletionPath) {
        List<PushDevice> linkedDevices = pushDeviceRepository.findAllByAccountId(account.getId());
        handOverToDevices(account, linkedDevices);
        accountRepository.delete(account);
        accountRepository.flush();
        apiUsageCounter.increment(ApiUsageGroup.ACCOUNT_DELETE);
        log.info("[account delete] deleted : accountId={}, path={}, unlinkedDevices={}", account.getId(), deletionPath,
                linkedDevices.size());
    }

    // 연결 기기에 관심 기술·받는 방식 복사 후 끊기 (알림이 끊기지 않게)
    private static void handOverToDevices(Account account, List<PushDevice> linkedDevices) {
        linkedDevices.forEach(linkedDevice -> {
            linkedDevice.updateInterests(account.getAlertInterests());
            linkedDevice.updateDigestSettings(account.getAlertDeliveryMode(), account.getDigestTime());
            linkedDevice.unlinkAccount();
        });
    }
}
