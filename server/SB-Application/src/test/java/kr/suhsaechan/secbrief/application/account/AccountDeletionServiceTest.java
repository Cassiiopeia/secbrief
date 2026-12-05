package kr.suhsaechan.secbrief.application.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountProvider;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 장기 미사용 삭제의 공급자 정리: 한 계정에서 예외가 나도 나머지는 계속, 못 끝낸 일은 기록
 */
class AccountDeletionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-05T00:00:00Z");

    private final AccountRepository accountRepository = mock(AccountRepository.class);
    private final ProviderAccountCleanupService providerAccountCleanupService = mock(ProviderAccountCleanupService.class);
    private final TransactionTemplate transactionTemplate = mock(TransactionTemplate.class);
    private final AccountDeletionService accountDeletionService = new AccountDeletionService(accountRepository,
            mock(PushDeviceRepository.class), mock(AdminAuditService.class), mock(ApiUsageCounter.class),
            providerAccountCleanupService, transactionTemplate, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void continuesCleanupAfterOneAccountThrows() {
        when(transactionTemplate.execute(any())).thenAnswer(invocation ->
                invocation.<TransactionCallback<?>>getArgument(0).doInTransaction(null));
        when(accountRepository.tryAcquireTransactionLock(anyLong())).thenReturn(true);
        when(accountRepository.findIdsByLastSeenAtBefore(any(Instant.class), any(Limit.class))).thenReturn(List.of(1L, 2L));
        when(accountRepository.findAllWithInterestsByIdIn(anyCollection())).thenReturn(List.of(
                Account.create("uid-broken", AccountProvider.GOOGLE, NOW), Account.create("uid-next", AccountProvider.GOOGLE, NOW)));
        when(providerAccountCleanupService.cleanUp("uid-broken")).thenThrow(new IllegalStateException("database down"));

        assertThat(accountDeletionService.deleteInactiveAccounts()).isEqualTo(2);

        verify(providerAccountCleanupService).recordUnfinished("uid-broken");
        verify(providerAccountCleanupService).cleanUp("uid-next");
    }
}
