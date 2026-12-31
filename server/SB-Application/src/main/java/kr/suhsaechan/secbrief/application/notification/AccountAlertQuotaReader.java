package kr.suhsaechan.secbrief.application.notification;

import java.time.Instant;
import java.time.LocalDate;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.member.account.AccountAlertLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 계정 1곳의 오늘 알림 상한 읽기: 설정값, 오늘 보낸 기록, 어제 넘친 것이 남았는지 (구독 CVE·사안 후속·묶음 공통)
 */
@Component
@RequiredArgsConstructor
class AccountAlertQuotaReader {

    private final AccountAlertLogRepository accountAlertLogRepository;
    private final SystemConfigService systemConfigService;

    AccountAlertDailyQuota read(long accountId, Instant now) {
        LocalDate today = AccountAlertDailyQuota.toAlertDate(now);
        return new AccountAlertDailyQuota(systemConfigService.getInt(ConfigKey.ACCOUNT_ALERT_DAILY_PUSH_LIMIT),
                accountAlertLogRepository.findPushed(accountId, today),
                accountAlertLogRepository.hasUndigested(accountId, today.minusDays(1)));
    }
}
