package kr.suhsaechan.secbrief.application.account;

import java.util.Optional;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로그아웃: 이 기기의 계정 연결 끊기 + 계정 관심 기술·받는 방식을 기기 행에 복사 (알림이 끊기지 않게)
 * 계정·기기 사본은 그대로 (계정이 없거나 기기가 없어도 성공)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountSignOutService {

    private final AccountRepository accountRepository;
    private final PushDeviceRepository pushDeviceRepository;

    @Transactional
    public void signOut(SignedInUser signedInUser, SignOutRequest request) {
        Optional<Account> account = accountRepository.findByFirebaseUid(signedInUser.firebaseUid());
        Optional<PushDevice> pushDevice = request == null || request.pushToken() == null ? Optional.empty()
                : pushDeviceRepository.findByPushToken(request.pushToken());
        boolean isUnlinked = false;
        if (account.isPresent() && pushDevice.isPresent() && account.get().getId().equals(pushDevice.get().getAccountId())) {
            PushDevice linkedDevice = pushDevice.get();
            linkedDevice.updateInterests(account.get().getAlertInterests());
            linkedDevice.updateDigestSettings(account.get().getAlertDeliveryMode(), account.get().getDigestTime());
            linkedDevice.unlinkAccount();
            isUnlinked = true;
        }
        log.info("[account sign out] signed out : hasAccount={}, isDeviceUnlinked={}", account.isPresent(), isUnlinked);
    }
}
