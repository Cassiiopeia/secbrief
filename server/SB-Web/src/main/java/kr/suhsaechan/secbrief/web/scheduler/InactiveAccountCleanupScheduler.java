package kr.suhsaechan.secbrief.web.scheduler;

import kr.suhsaechan.secbrief.application.account.AccountDeletionService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 장기 미사용 계정 삭제 틱 (하루 1번, #127): 마지막 접속 2년 지난 계정과 그 저장·관심 기술·읽음·좋아요
 * secbrief.account.cleanup-enabled=false 면 빈을 만들지 않음 (테스트는 서비스를 직접 부름)
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "secbrief.account.cleanup-enabled", havingValue = "true", matchIfMissing = true)
public class InactiveAccountCleanupScheduler {

    private final AccountDeletionService accountDeletionService;

    @Scheduled(fixedDelayString = "${secbrief.account.cleanup-tick-milliseconds}",
            initialDelayString = "${secbrief.account.cleanup-initial-delay-milliseconds}")
    public void deleteInactiveAccounts() {
        accountDeletionService.deleteInactiveAccounts();
    }
}
