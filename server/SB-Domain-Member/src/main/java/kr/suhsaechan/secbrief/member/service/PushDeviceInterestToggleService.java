package kr.suhsaechan.secbrief.member.service;

import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import java.util.EnumSet;
import java.util.Optional;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.dto.DigestSettingsResponse;
import kr.suhsaechan.secbrief.member.dto.InterestToggleRequest;
import kr.suhsaechan.secbrief.member.dto.InterestsResponse;
import kr.suhsaechan.secbrief.member.dto.PushDeviceResponse;
import kr.suhsaechan.secbrief.member.dto.QuietHoursResponse;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.entity.QuietHours;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 관심 기술 1개 켜고 끄기: 켬 > 기기 찾기(없으면 만듦) > 추가, 끔 > 빼기 > 받을 알림이 없으면 기기 삭제 (#128)
 * code 가 카탈로그에 있는지는 응용 계층이 확인 (이 서비스는 저장만, 토큰은 로그에 남기지 않음)
 */
@Slf4j
@Service
public class PushDeviceInterestToggleService {

    private final PushDeviceRepository pushDeviceRepository;
    private final AccountRepository accountRepository;
    private final TransactionTemplate transactionTemplate;

    public PushDeviceInterestToggleService(PushDeviceRepository pushDeviceRepository, AccountRepository accountRepository,
                                           PlatformTransactionManager transactionManager) {
        this.pushDeviceRepository = pushDeviceRepository;
        this.accountRepository = accountRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /**
     * 관심 기술 1개 켜고 끄기 > 저장된 전체 설정 (기기를 지웠으면 지운 행의 방해 금지 시간·받는 방식)
     * 같은 토큰이 동시에 처음 들어오면 유일 제약 위반 > 한 번 다시 (두 번째는 기존 행을 고침)
     * 계정 연결 기기: 로그인 토큰 없으면 읽기만, 다른 계정이면 PUSH_DEVICE_LINKED_TO_OTHER_ACCOUNT (409)
     */
    public PushDeviceResponse toggleInterest(InterestToggleRequest request, Long signedInAccountId) {
        try {
            return transactionTemplate.execute(status -> applyInterestToggle(request, signedInAccountId));
        } catch (DataIntegrityViolationException exception) {
            return transactionTemplate.execute(status -> applyInterestToggle(request, signedInAccountId));
        }
    }

    private PushDeviceResponse applyInterestToggle(InterestToggleRequest request, Long signedInAccountId) {
        Optional<PushDevice> existingDevice = pushDeviceRepository.findForUpdateByPushToken(request.pushToken());
        if (existingDevice.filter(device -> device.isReadOnlyFor(signedInAccountId)).isPresent()) {
            return PushDeviceService.toReadOnlyResponse(existingDevice.get());
        }
        if (existingDevice.filter(device -> device.isLinkedToOtherThan(signedInAccountId)).isPresent()) {
            throw new CustomException(ErrorCode.PUSH_DEVICE_LINKED_TO_OTHER_ACCOUNT);
        }
        Optional<Account> linkedAccount = existingDevice.map(PushDevice::getAccountId).flatMap(accountRepository::findById);
        if (linkedAccount.isPresent()) {
            return toggleAccountInterest(request, existingDevice.get(), linkedAccount.get());
        }
        return Boolean.TRUE.equals(request.isSubscribed())
                ? subscribe(request, existingDevice)
                : unsubscribe(request, existingDevice);
    }

    // 계정이 연결된 기기 (#127): 관심 기술은 계정에만 (기기 행은 지우지 않음)
    private PushDeviceResponse toggleAccountInterest(InterestToggleRequest request, PushDevice pushDevice, Account account) {
        pushDevice.updatePlatform(request.platform());
        account.toggleInterest(request.kind(), request.code(), Boolean.TRUE.equals(request.isSubscribed()));
        logToggled(request, account.getInterests().size());
        return new PushDeviceResponse(pushDevice.getEnabledAlertCategories().stream().sorted().toList(),
                QuietHoursResponse.from(pushDevice.getQuietHours()), InterestsResponse.from(account.getAlertInterests()),
                new DigestSettingsResponse(account.getAlertDeliveryMode(), account.getDigestTime()));
    }

    // 켬: 없는 기기는 켠 종류 없이 새로 만듦 (방해 금지 시간·받는 방식 기본값)
    private PushDeviceResponse subscribe(InterestToggleRequest request, Optional<PushDevice> existingDevice) {
        PushDevice pushDevice = existingDevice.orElseGet(() -> PushDevice.create(request.pushToken(), request.platform(),
                EnumSet.noneOf(AlertCategory.class)));
        pushDevice.updatePlatform(request.platform());
        pushDevice.addInterest(request.toPushDeviceInterest());
        if (existingDevice.isEmpty()) {
            // 유일 제약 위반을 이 트랜잭션 안에서 드러내려고 바로 반영
            pushDeviceRepository.saveAndFlush(pushDevice);
        }
        logToggled(request, pushDevice.getInterests().size());
        return toSavedResponse(pushDevice);
    }

    // 끔: 모르는(지운) code 도 그냥 뺌, 없는 기기는 만들지 않고 기본값
    private PushDeviceResponse unsubscribe(InterestToggleRequest request, Optional<PushDevice> existingDevice) {
        if (existingDevice.isEmpty()) {
            logToggled(request, 0);
            return PushDeviceResponse.unregistered(QuietHours.disabledByDefault(), DigestSettingsResponse.defaultSettings());
        }
        PushDevice pushDevice = existingDevice.get();
        pushDevice.updatePlatform(request.platform());
        pushDevice.removeInterest(request.toPushDeviceInterest());
        logToggled(request, pushDevice.getInterests().size());
        if (pushDevice.hasNoAlertSubscription()) {
            // 받을 알림이 없으면 행 삭제, 방해 금지 시간·받는 방식은 지운 행의 값 그대로 (#119 규칙)
            QuietHours keptQuietHours = pushDevice.getQuietHours();
            DigestSettingsResponse keptDigest = DigestSettingsResponse.from(pushDevice);
            pushDeviceRepository.delete(pushDevice);
            return PushDeviceResponse.unregistered(keptQuietHours, keptDigest);
        }
        return toSavedResponse(pushDevice);
    }

    // 켠 종류는 enum 선언 순서, 관심 기술은 글자순
    private static PushDeviceResponse toSavedResponse(PushDevice pushDevice) {
        return new PushDeviceResponse(pushDevice.getEnabledAlertCategories().stream().sorted().toList(),
                QuietHoursResponse.from(pushDevice.getQuietHours()), InterestsResponse.from(pushDevice.getAlertInterests()),
                DigestSettingsResponse.from(pushDevice));
    }

    private static void logToggled(InterestToggleRequest request, int interestCount) {
        log.info("[push device] interest toggled : platform={}, kind={}, isSubscribed={}, interests={}",
                request.platform(), request.kind(), request.isSubscribed(), interestCount);
    }
}
