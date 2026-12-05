package kr.suhsaechan.secbrief.application.account;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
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
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountDeletionService {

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
        providerAccountCleanupService.cleanUp(signedInUser.firebaseUid());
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
        return new AdminAccountDeletionResult(firebaseUid, providerAccountCleanupService.cleanUp(firebaseUid));
    }

    /** 장기 미사용 삭제: 마지막 접속 2년 지난 계정 > 지운 수 */
    public int deleteInactiveAccounts() {
        List<String> deletedFirebaseUids = transactionTemplate.execute(status -> {
            List<Account> inactiveAccounts = accountRepository.findAllById(accountRepository.findIdsByLastSeenAtBefore(
                    InactiveAccountPolicy.toDeletionCutoff(clock.instant())));
            inactiveAccounts.forEach(account -> deleteAccount(account, "inactive"));
            return inactiveAccounts.stream().map(Account::getFirebaseUid).toList();
        });
        deletedFirebaseUids.forEach(providerAccountCleanupService::cleanUp);
        if (!deletedFirebaseUids.isEmpty()) {
            log.info("[account cleanup] deleted inactive accounts : count={}", deletedFirebaseUids.size());
        }
        return deletedFirebaseUids.size();
    }
    // 연결 기기에 관심 기술·받는 방식 복사 후 끊기 (알림이 끊기지 않게) > 계정 삭제 (관심 기술은 JPA, 저장·읽음·좋아요는 DB 연쇄)
    private void deleteAccount(Account account, String deletionPath) {
        List<PushDevice> linkedDevices = pushDeviceRepository.findAllByAccountId(account.getId());
        linkedDevices.forEach(linkedDevice -> {
            linkedDevice.updateInterests(account.getAlertInterests());
            linkedDevice.updateDigestSettings(account.getAlertDeliveryMode(), account.getDigestTime());
            linkedDevice.unlinkAccount();
        });
        accountRepository.delete(account);
        accountRepository.flush();
        apiUsageCounter.increment(ApiUsageGroup.ACCOUNT_DELETE);
        log.info("[account delete] deleted : accountId={}, path={}, unlinkedDevices={}", account.getId(), deletionPath,
                linkedDevices.size());
    }
}
