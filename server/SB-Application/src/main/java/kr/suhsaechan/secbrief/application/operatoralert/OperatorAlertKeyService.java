package kr.suhsaechan.secbrief.application.operatoralert;

import java.util.Optional;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.operation.alert.webpush.VapidKeyPair;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * 운영자 알림 서버 키 (VAPID): 설정 저장소 비밀값(암호화)에서 읽기, 처음 등록 때 만들기
 * 새 외부 비밀값을 받지 않음 (마스터 키로 암호화해 DB 에 둠). 두 서버가 동시에 만들면 먼저 저장한 키를 씀
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OperatorAlertKeyService {

    private static final String KEY_CREATE_REASON = "operator alert key created";

    private final SystemConfigService systemConfigService;

    /** 저장된 키 (없음·못 읽음은 빈 값: 발송을 쉼) */
    public Optional<VapidKeyPair> findKeyPair() {
        String storedValue = systemConfigService.getSecret(ConfigKey.OPERATOR_ALERT_VAPID_KEY_PAIR);
        if (storedValue.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(VapidKeyPair.fromStoredValue(storedValue));
        } catch (IllegalArgumentException exception) {
            log.warn("[operator alert] stored key unreadable");
            return Optional.empty();
        }
    }

    /** 키 읽기, 없으면 만들어 저장 (마스터 키가 없거나 저장한 키를 못 풀면 OPERATOR_ALERT_KEY_UNAVAILABLE) */
    public VapidKeyPair findOrCreateKeyPair() {
        Optional<VapidKeyPair> storedKeyPair = findKeyPair();
        if (storedKeyPair.isPresent()) {
            return storedKeyPair.get();
        }
        // 저장한 키가 있는데 못 풂: 새로 만들면 기존 기기가 모두 끊기므로 만들지 않음
        if (!systemConfigService.canStoreSecret()
                || systemConfigService.hasUnreadableSecret(ConfigKey.OPERATOR_ALERT_VAPID_KEY_PAIR)) {
            throw new CustomException(ErrorCode.OPERATOR_ALERT_KEY_UNAVAILABLE);
        }
        VapidKeyPair createdKeyPair = VapidKeyPair.generate();
        try {
            systemConfigService.update(ConfigKey.OPERATOR_ALERT_VAPID_KEY_PAIR, createdKeyPair.toStoredValue(),
                    SystemConfigService.SYSTEM_ACTOR, KEY_CREATE_REASON);
            log.info("[operator alert] key created");
        } catch (DataIntegrityViolationException exception) {
            // 다른 서버가 먼저 저장함 (설정 키 유일 제약)
            log.info("[operator alert] key already created by another server");
        }
        return findKeyPair().orElseThrow(() -> new CustomException(ErrorCode.OPERATOR_ALERT_KEY_UNAVAILABLE));
    }
}
