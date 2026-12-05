package kr.suhsaechan.secbrief.member.service;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.dto.PaperDigestSettingsRequest;
import kr.suhsaechan.secbrief.member.dto.PaperDigestSettingsResponse;
import kr.suhsaechan.secbrief.member.entity.PaperDigestSettings;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.entity.QuietHours;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 논문 묶음 알림 설정 (#193): 기기 찾기(켤 때 없으면 만듦) > 시간대·주기·분야 저장 > 끄면서 받을 알림이 없으면 기기 삭제
 * 분야 code 가 보이는 분야인지는 응용 계층이 거름 (이 서비스는 저장만, 토큰은 로그에 남기지 않음)
 */
@Slf4j
@Service
public class PushDevicePaperDigestService {

    private final PushDeviceRepository pushDeviceRepository;
    private final TransactionTemplate transactionTemplate;

    public PushDevicePaperDigestService(PushDeviceRepository pushDeviceRepository,
                                        PlatformTransactionManager transactionManager) {
        this.pushDeviceRepository = pushDeviceRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /**
     * 설정 저장 > 저장된 설정 (같은 토큰이 동시에 처음 들어오면 유일 제약 위반 > 한 번 다시)
     * visibleTopicCodes: 요청 분야 중 보이는 분야만 (응용 계층이 거른 값), 모르는 시간대는 INVALID_TIME_ZONE
     * 계정 연결 기기: 로그인 토큰 없으면 읽기만, 다른 계정이면 PUSH_DEVICE_LINKED_TO_OTHER_ACCOUNT (409), 행은 지우지 않음
     */
    public PaperDigestSettingsResponse updatePaperDigest(PaperDigestSettingsRequest request, Set<String> visibleTopicCodes,
                                                         Long signedInAccountId) {
        if (request.timeZone() != null) {
            validateTimeZone(request.timeZone());
        }
        try {
            return transactionTemplate.execute(status -> applyPaperDigest(request, visibleTopicCodes, signedInAccountId));
        } catch (DataIntegrityViolationException exception) {
            return transactionTemplate.execute(status -> applyPaperDigest(request, visibleTopicCodes, signedInAccountId));
        }
    }

    private PaperDigestSettingsResponse applyPaperDigest(PaperDigestSettingsRequest request, Set<String> visibleTopicCodes,
                                                         Long signedInAccountId) {
        DayOfWeek dayOfWeek = Optional.ofNullable(request.dayOfWeek()).orElse(PaperDigestSettings.DEFAULT_DAY_OF_WEEK);
        LocalTime deliveryTime = Optional.ofNullable(request.deliveryTime()).orElse(PaperDigestSettings.DEFAULT_DELIVERY_TIME);
        PaperDigestSettings requestedSettings = new PaperDigestSettings(request.cadence(), dayOfWeek, deliveryTime);
        Optional<PushDevice> existingDevice = pushDeviceRepository.findForUpdateByPushToken(request.pushToken());
        if (existingDevice.filter(device -> device.isReadOnlyFor(signedInAccountId)).isPresent()) {
            log.info("[push device] paper digest ignored : linked device without sign in");
            return PaperDigestSettingsResponse.from(existingDevice.get());
        }
        if (existingDevice.filter(device -> device.isLinkedToOtherThan(signedInAccountId)).isPresent()) {
            throw new CustomException(ErrorCode.PUSH_DEVICE_LINKED_TO_OTHER_ACCOUNT);
        }
        // 끄는데 기기가 없으면 만들지 않음
        if (existingDevice.isEmpty() && !requestedSettings.isEnabled()) {
            return PaperDigestSettingsResponse.unregistered(visibleTopicCodes.stream().sorted().toList(), dayOfWeek,
                    deliveryTime, Optional.ofNullable(request.timeZone()).orElse(QuietHours.DEFAULT_TIME_ZONE));
        }
        PushDevice pushDevice = existingDevice.orElseGet(() -> PushDevice.create(request.pushToken(), request.platform(),
                EnumSet.noneOf(AlertCategory.class)));
        pushDevice.updatePlatform(request.platform());
        if (request.timeZone() != null) {
            QuietHours quietHours = pushDevice.getQuietHours();
            pushDevice.updateQuietHours(new QuietHours(quietHours.isEnabled(), quietHours.getStartTime(),
                    quietHours.getEndTime(), request.timeZone()));
        }
        pushDevice.updatePaperDigest(requestedSettings, visibleTopicCodes);
        log.info("[push device] paper digest updated : platform={}, cadence={}, topics={}", request.platform(),
                request.cadence(), visibleTopicCodes.size());
        // 계정 연결 기기는 관심 기술이 계정에 있어 남김
        if (!pushDevice.isLinkedToAccount() && pushDevice.hasNoAlertSubscription()) {
            // 받을 알림이 없으면 행 삭제 (#119 규칙), 응답은 요청 값 그대로
            pushDeviceRepository.delete(pushDevice);
            return PaperDigestSettingsResponse.unregistered(visibleTopicCodes.stream().sorted().toList(), dayOfWeek,
                    deliveryTime, pushDevice.getQuietHours().getTimeZone());
        }
        if (existingDevice.isEmpty()) {
            // 유일 제약 위반을 이 트랜잭션 안에서 드러내려고 바로 반영
            pushDeviceRepository.saveAndFlush(pushDevice);
        }
        return PaperDigestSettingsResponse.from(pushDevice);
    }

    private static void validateTimeZone(String timeZone) {
        try {
            ZoneId.of(timeZone);
        } catch (DateTimeException exception) {
            throw new CustomException(ErrorCode.INVALID_TIME_ZONE);
        }
    }
}
