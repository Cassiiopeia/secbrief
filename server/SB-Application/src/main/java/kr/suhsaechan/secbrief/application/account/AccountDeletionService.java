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
import org.springframework.transaction.annotation.Transactional;

/**
 * 계정 삭제 3경로 (설계 §5): 앱(로그인 사용자), 관리자(이메일 요청, 감사 기록), 장기 미사용(2년)
 * 지우는 것: 계정·관심 기술·저장·읽음·계정 좋아요 (DB 연쇄 삭제), 연결 기기는 연결만 끊음. Firebase 사용자는 앱·콘솔이 지움
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountDeletionService {

    private final AccountRepository accountRepository;
    private final PushDeviceRepository pushDeviceRepository;
    private final AdminAuditService adminAuditService;
    private final ApiUsageCounter apiUsageCounter;
    private final Clock clock;

    /** 앱 삭제: 계정이 없어도 성공 (Firebase 삭제만 다시 할 때) > 지웠는지 */
    @Transactional
    public boolean deleteSignedInAccount(SignedInUser signedInUser) {
        Optional<Account> account = accountRepository.findByFirebaseUid(signedInUser.firebaseUid());
        account.ifPresent(foundAccount -> deleteAccount(foundAccount, "app"));
        return account.isPresent();
    }

    /**
     * 관리자 삭제 (이메일 요청): 없는 번호 ACCOUNT_NOT_FOUND > Firebase uid (콘솔에서 지우라고 화면에 보여 줌)
     */
    @Transactional
    public String deleteByAdmin(long accountId, String adminUsername, String reason) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new CustomException(ErrorCode.ACCOUNT_NOT_FOUND));
        String firebaseUid = account.getFirebaseUid();
        deleteAccount(account, "admin");
        adminAuditService.record(adminUsername, AdminAuditAction.ACCOUNT_DELETE, String.valueOf(accountId),
                reason == null || reason.isBlank() ? null : reason.strip());
        return firebaseUid;
    }

    /** 장기 미사용 삭제: 마지막 접속 2년 지난 계정 > 지운 수 */
    @Transactional
    public int deleteInactiveAccounts() {
        List<Long> inactiveAccountIds = accountRepository.findIdsByLastSeenAtBefore(
                InactiveAccountPolicy.toDeletionCutoff(clock.instant()));
        accountRepository.findAllById(inactiveAccountIds).forEach(account -> deleteAccount(account, "inactive"));
        if (!inactiveAccountIds.isEmpty()) {
            log.info("[account cleanup] deleted inactive accounts : count={}", inactiveAccountIds.size());
        }
        return inactiveAccountIds.size();
    }

    // 연결 기기 끊기 > 계정 삭제 (관심 기술은 JPA, 저장·읽음·좋아요는 DB 연쇄)
    private void deleteAccount(Account account, String deletionPath) {
        List<PushDevice> linkedDevices = pushDeviceRepository.findAllByAccountId(account.getId());
        linkedDevices.forEach(PushDevice::unlinkAccount);
        accountRepository.delete(account);
        accountRepository.flush();
        apiUsageCounter.increment(ApiUsageGroup.ACCOUNT_DELETE);
        log.info("[account delete] deleted : accountId={}, path={}, unlinkedDevices={}", account.getId(), deletionPath,
                linkedDevices.size());
    }
}
