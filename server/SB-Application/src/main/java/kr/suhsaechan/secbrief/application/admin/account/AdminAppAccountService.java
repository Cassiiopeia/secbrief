package kr.suhsaechan.secbrief.application.admin.account;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.application.account.AccountDeletionService;
import kr.suhsaechan.secbrief.application.account.AdminAccountDeletionResult;
import kr.suhsaechan.secbrief.application.account.KakaoLoginReadiness;
import kr.suhsaechan.secbrief.application.account.KakaoUnlinker;
import kr.suhsaechan.secbrief.application.account.ProviderAccountCleanupService;
import kr.suhsaechan.secbrief.member.account.ProviderCleanupFailure;
import kr.suhsaechan.secbrief.member.account.ProviderCleanupFailureRepository;
import kr.suhsaechan.secbrief.application.account.InactiveAccountPolicy;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountRow;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountService;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageKind;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountProvider;
import kr.suhsaechan.secbrief.member.account.AccountCveResponseRepository;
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

    // 화면에 보일 실패 목록 상한
    private static final int MAXIMUM_CLEANUP_FAILURE_COUNT = 50;

    private final AccountRepository accountRepository;
    private final AccountSavedArticleRepository accountSavedArticleRepository;
    private final AccountReadArticleRepository accountReadArticleRepository;
    private final ArticleLikeRepository articleLikeRepository;
    private final AccountCveResponseRepository accountCveResponseRepository;
    private final PushDeviceRepository pushDeviceRepository;
    private final AdminUsageCountService adminUsageCountService;
    private final AccountDeletionService accountDeletionService;
    private final ProviderAccountCleanupService providerAccountCleanupService;
    private final ProviderCleanupFailureRepository providerCleanupFailureRepository;
    private final KakaoLoginReadiness kakaoLoginReadiness;
    private final KakaoUnlinker kakaoUnlinker;
    private final SystemConfigService systemConfigService;
    private final AdminRecentAccountQuery adminRecentAccountQuery;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AdminAppAccountSummary loadSummary() {
        Instant deletionCutoff = InactiveAccountPolicy.toDeletionCutoff(clock.instant());
        return new AdminAppAccountSummary(accountRepository.count(),
                accountRepository.countByProvider(AccountProvider.APPLE),
                accountRepository.countByProvider(AccountProvider.GOOGLE),
                accountRepository.countByProvider(AccountProvider.KAKAO),
                pushDeviceRepository.countByAccountIdIsNotNull(),
                accountRepository.countByLastSeenAtBefore(deletionCutoff.plus(DELETION_SCHEDULE_WINDOW)),
                accountCveResponseRepository.countAllByStatus());
    }

    /** 일별 가입·로그인·삭제·인증 실패·Apple 연결 끊기 실패 (오늘·7일·30일) */
    public List<AdminUsageCountRow> loadAccountUsageRows() {
        return adminUsageCountService.summarize(ApiUsageKind.ACCOUNT);
    }

    @Transactional(readOnly = true)
    public Optional<AdminAppAccountDetail> findDetail(long accountId) {
        return accountRepository.findById(accountId).map(this::toDetail);
    }

    /** 이메일 요청 삭제 */
    public AdminAccountDeletionResult deleteAccount(long accountId, String adminUsername, String reason) {
        return accountDeletionService.deleteByAdmin(accountId, adminUsername, reason);
    }

    /** 삭제 후처리 실패 목록 (최근 것부터) */
    public List<ProviderCleanupFailure> findCleanupFailures() {
        return providerCleanupFailureRepository.findRecent(MAXIMUM_CLEANUP_FAILURE_COUNT);
    }

    /** 다시 시도 > 성공했는지 */
    public boolean retryCleanup(long failureId) {
        return providerAccountCleanupService.retry(failureId);
    }

    /** 카카오 로그인 운영 설정(네이티브 앱 키·서비스 계정)이 있는지 (값은 보이지 않음) */
    public boolean isKakaoLoginConfigured() {
        return kakaoLoginReadiness.isKakaoLoginConfigured();
    }

    /** 카카오 연결 끊기 운영 설정(어드민 키)이 있는지 (값은 보이지 않음) */
    public boolean isKakaoUnlinkConfigured() {
        return kakaoUnlinker.isKakaoUnlinkConfigured();
    }

    /** 최근 가입 순 계정 목록 (이름·이메일·uid 없음) */
    public List<AdminRecentAccountRow> findRecentAccounts() {
        return adminRecentAccountQuery.findRecentAccounts();
    }

    /** 계정 기능 스위치·운영 설정 여부 (설정 값은 읽지 않음) */
    public AdminAccountFeatureStatus loadFeatureStatus() {
        return new AdminAccountFeatureStatus(systemConfigService.getBoolean(ConfigKey.ACCOUNT_FEATURES_ENABLED),
                systemConfigService.getBoolean(ConfigKey.AUTH_KAKAO_ENABLED), isKakaoLoginConfigured(),
                isKakaoUnlinkConfigured(), systemConfigService.getBoolean(ConfigKey.FOLLOWED_STORY_ALERT_ENABLED),
                systemConfigService.getBoolean(ConfigKey.INACTIVE_ACCOUNT_PUSH_ENABLED));
    }

    private AdminAppAccountDetail toDetail(Account account) {
        return new AdminAppAccountDetail(account.getId(), account.getProvider(), account.getCreatedAt(),
                account.getLastSeenAt(), InactiveAccountPolicy.toScheduledDeletionDate(account.getLastSeenAt()),
                accountSavedArticleRepository.countByAccountId(account.getId()), account.getInterests().size(),
                accountReadArticleRepository.countByAccountId(account.getId()),
                articleLikeRepository.countByAccountId(account.getId()),
                pushDeviceRepository.countByAccountId(account.getId()), account.getFirebaseUid(),
                accountCveResponseRepository.countByAccountId(account.getId()));
    }
}
