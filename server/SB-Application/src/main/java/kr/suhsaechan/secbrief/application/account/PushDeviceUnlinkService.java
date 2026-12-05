package kr.suhsaechan.secbrief.application.account;

import java.util.Optional;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.common.crypto.RandomSecret;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 해제 키로 푸시 기기 연결 끊기 (로그인 토큰 없음: 오프라인 로그아웃을 다음 실행 때 마저 함)
 * 해제·없는 기기·연결 없는 기기·틀린 키 모두 같은 성공 응답 (연결 여부를 알리지 않음), 틀린 키는 로그·일별 집계만
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PushDeviceUnlinkService {

    private final PushDeviceRepository pushDeviceRepository;
    private final AccountRepository accountRepository;
    private final ApiUsageCounter apiUsageCounter;

    @Transactional
    public void unlink(PushDeviceUnlinkRequest request) {
        Optional<PushDevice> linkedDevice = pushDeviceRepository.findForUpdateByPushToken(request.pushToken())
                .filter(PushDevice::isLinkedToAccount);
        if (linkedDevice.isEmpty()) {
            return;
        }
        PushDevice pushDevice = linkedDevice.get();
        if (!pushDevice.isUnlinkKeyHashMatched(RandomSecret.toSha256Hex(request.unlinkKey()))) {
            log.info("[push device unlink] ignored : key mismatch");
            apiUsageCounter.increment(ApiUsageGroup.PUSH_UNLINK_KEY_MISMATCH);
            return;
        }
        Account account = accountRepository.findById(pushDevice.getAccountId())
                .orElseThrow(() -> new IllegalStateException("linked account missing"));
        pushDevice.unlinkKeeping(account.getAlertInterests(), account.getAlertDeliveryMode(), account.getDigestTime());
        log.info("[push device unlink] unlinked : accountId={}", account.getId());
    }
}
