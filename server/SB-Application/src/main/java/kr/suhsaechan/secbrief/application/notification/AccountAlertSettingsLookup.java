package kr.suhsaechan.secbrief.application.notification;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountAlertSettings;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 계정이 연결된 기기들의 계정 알림 값 한 번에 읽기 (#127): 기기 번호 > 계정 관심 기술·받는 방식·요약 시각
 * 연결 안 된 기기는 결과에 없음 (기기 값을 씀)
 */
@Component
@RequiredArgsConstructor
public class AccountAlertSettingsLookup {

    private final AccountRepository accountRepository;

    public Map<Long, AccountAlertSettings> findByDeviceId(Collection<PushDevice> pushDevices) {
        Set<Long> accountIds = pushDevices.stream().map(PushDevice::getAccountId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (accountIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, AccountAlertSettings> settingsByAccountId = accountRepository.findAllWithInterestsByIdIn(accountIds).stream()
                .collect(Collectors.toMap(Account::getId, Account::toAlertSettings));
        return pushDevices.stream()
                .filter(pushDevice -> pushDevice.getAccountId() != null
                        && settingsByAccountId.containsKey(pushDevice.getAccountId()))
                .collect(Collectors.toMap(PushDevice::getId,
                        pushDevice -> settingsByAccountId.get(pushDevice.getAccountId()), (first, second) -> first));
    }

    /** 기기 1대 (연결 안 됐으면 null) */
    public AccountAlertSettings findForDevice(PushDevice pushDevice) {
        return findByDeviceId(List.of(pushDevice)).get(pushDevice.getId());
    }
}
