package kr.suhsaechan.secbrief.application.admin.account;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.application.account.AccountDeletionService;
import kr.suhsaechan.secbrief.application.account.InactiveAccountPolicy;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountRow;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountService;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageKind;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountProvider;
import kr.suhsaechan.secbrief.member.account.AccountReadArticleRepository;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.account.AccountSavedArticleRepository;
import kr.suhsaechan.secbrief.member.reaction.ArticleLikeRepository;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 앱 계정 화면 (#127): 숫자 카드, 일별 가입·로그인·삭제·인증 실패, 계정 번호로 상세, 이메일 요청 삭제(감사 기록)
 */
@Service
@RequiredArgsConstructor
public class AdminAppAccountService {

    // 삭제 예정 수: 30일 안에 2년이 차는 계정
    private static final Duration DELETION_SCHEDULE_WINDOW = Duration.ofDays(30);

    private final AccountRepository accountRepository;
    private final AccountSavedArticleRepository accountSavedArticleRepository;
    private final AccountReadArticleRepository accountReadArticleRepository;
    private final ArticleLikeRepository articleLikeRepository;
    private final PushDeviceRepository pushDeviceRepository;
    private final AdminUsageCountService adminUsageCountService;
    private final AccountDeletionService accountDeletionService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AdminAppAccountSummary loadSummary() {
        Instant deletionCutoff = InactiveAccountPolicy.toDeletionCutoff(clock.instant());
        return new AdminAppAccountSummary(accountRepository.count(),
                accountRepository.countByProvider(AccountProvider.APPLE),
                accountRepository.countByProvider(AccountProvider.GOOGLE),
                pushDeviceRepository.countByAccountIdIsNotNull(),
                accountRepository.countByLastSeenAtBefore(deletionCutoff.plus(DELETION_SCHEDULE_WINDOW)));
    }

    /** 일별 가입·로그인·삭제·인증 실패·Apple 연결 끊기 실패 (오늘·7일·30일) */
    public List<AdminUsageCountRow> loadAccountUsageRows() {
        return adminUsageCountService.summarize(ApiUsageKind.ACCOUNT);
    }

    @Transactional(readOnly = true)
    public Optional<AdminAppAccountDetail> findDetail(long accountId) {
        return accountRepository.findById(accountId).map(this::toDetail);
    }

    /** 이메일 요청 삭제 > Firebase uid (콘솔에서 지우라고 안내) */
    public String deleteAccount(long accountId, String adminUsername, String reason) {
        return accountDeletionService.deleteByAdmin(accountId, adminUsername, reason);
    }

    private AdminAppAccountDetail toDetail(Account account) {
        return new AdminAppAccountDetail(account.getId(), account.getProvider(), account.getCreatedAt(),
                account.getLastSeenAt(), InactiveAccountPolicy.toScheduledDeletionDate(account.getLastSeenAt()),
                accountSavedArticleRepository.countByAccountId(account.getId()), account.getInterests().size(),
                accountReadArticleRepository.countByAccountId(account.getId()),
                articleLikeRepository.countByAccountId(account.getId()),
                pushDeviceRepository.countByAccountId(account.getId()), account.getFirebaseUid());
    }
}
