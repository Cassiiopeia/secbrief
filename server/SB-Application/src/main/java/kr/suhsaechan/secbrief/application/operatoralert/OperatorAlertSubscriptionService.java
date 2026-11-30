package kr.suhsaechan.secbrief.application.operatoralert;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.operation.alert.OperatorAlertSubscription;
import kr.suhsaechan.secbrief.operation.alert.OperatorAlertSubscriptionRepository;
import kr.suhsaechan.secbrief.operation.alert.webpush.WebPushEndpointPolicy;
import kr.suhsaechan.secbrief.operation.alert.webpush.WebPushKeyCodec;
import kr.suhsaechan.secbrief.operation.alert.webpush.WebPushSendResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자 알림 기기: 등록(주소·키 검사 > 새로 만들기 또는 갱신 > 관리자 기록), 해제, 표, 전달 결과 반영(구독 없어짐 > 삭제)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OperatorAlertSubscriptionService {

    // 브라우저 인증값 길이 (16바이트, RFC 8291)
    private static final int AUTH_SECRET_LENGTH = 16;
    // 화면 비교용 구독 지문 길이 (SHA-256 16진 앞 16자)
    private static final int ENDPOINT_FINGERPRINT_LENGTH = 16;
    private static final String DEFAULT_DEVICE_LABEL = "이름 없는 브라우저";
    private static final ZoneId BASE_ENTITY_ZONE = ZoneId.of("Asia/Seoul");

    private final OperatorAlertSubscriptionRepository operatorAlertSubscriptionRepository;
    private final WebPushEndpointPolicy webPushEndpointPolicy;
    private final AdminAuditService adminAuditService;
    private final Clock clock;

    /**
     * 등록: 구독 주소 검사(허용한 푸시 서비스) > 공개키(P-256 65바이트)·인증값(16바이트) 검사 > 같은 주소면 갱신 > 관리자 기록
     */
    @Transactional
    public OperatorAlertDeviceRow register(String adminUsername, String endpoint, String p256dhKey, String authSecret,
                                           String deviceLabel) {
        if (!webPushEndpointPolicy.isAllowedEndpoint(endpoint, OperatorAlertSubscription.MAXIMUM_ENDPOINT_LENGTH)) {
            throw new CustomException(ErrorCode.OPERATOR_ALERT_ENDPOINT_NOT_ALLOWED);
        }
        validateKeys(p256dhKey, authSecret);
        String normalizedEndpoint = endpoint.strip();
        String safeDeviceLabel = toSafeDeviceLabel(deviceLabel);
        OperatorAlertSubscription subscription = operatorAlertSubscriptionRepository.findByEndpoint(normalizedEndpoint)
                .map(existing -> {
                    existing.renew(adminUsername, p256dhKey.strip(), authSecret.strip(), safeDeviceLabel);
                    return existing;
                })
                .orElseGet(() -> operatorAlertSubscriptionRepository.save(OperatorAlertSubscription.create(
                        adminUsername, normalizedEndpoint, p256dhKey.strip(), authSecret.strip(), safeDeviceLabel)));
        String pushServiceHost = toHost(normalizedEndpoint);
        adminAuditService.record(adminUsername, AdminAuditAction.OPERATOR_ALERT_DEVICE_REGISTER,
                String.valueOf(subscription.getId()), safeDeviceLabel + " (" + pushServiceHost + ")");
        log.info("[operator alert] device registered : id={}, host={}", subscription.getId(), pushServiceHost);
        return toRow(subscription);
    }

    @Transactional
    public void remove(long subscriptionId, String adminUsername) {
        OperatorAlertSubscription subscription = operatorAlertSubscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new CustomException(ErrorCode.OPERATOR_ALERT_SUBSCRIPTION_NOT_FOUND));
        operatorAlertSubscriptionRepository.delete(subscription);
        adminAuditService.record(adminUsername, AdminAuditAction.OPERATOR_ALERT_DEVICE_REMOVE,
                String.valueOf(subscriptionId), subscription.getDeviceLabel());
        log.info("[operator alert] device removed : id={}", subscriptionId);
    }

    @Transactional(readOnly = true)
    public List<OperatorAlertDeviceRow> findAllDevices() {
        return operatorAlertSubscriptionRepository.findAllByOrderByIdAsc().stream().map(OperatorAlertSubscriptionService::toRow)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OperatorAlertSubscription> findAllSubscriptions() {
        return operatorAlertSubscriptionRepository.findAllByOrderByIdAsc();
    }

    /** 전달 결과 반영 (구독 번호 > 결과): 성공·실패 시각, 구독 없어짐(404·410)은 삭제 */
    @Transactional
    public void recordDeliveryResults(Map<Long, WebPushSendResult> resultBySubscriptionId) {
        Instant now = clock.instant();
        resultBySubscriptionId.forEach((subscriptionId, result) ->
                operatorAlertSubscriptionRepository.findById(subscriptionId).ifPresent(subscription -> {
                    switch (result) {
                        case DELIVERED -> subscription.recordSuccess(now);
                        case FAILED -> subscription.recordFailure(now);
                        case SUBSCRIPTION_GONE -> {
                            operatorAlertSubscriptionRepository.delete(subscription);
                            log.info("[operator alert] device removed, subscription gone : id={}", subscriptionId);
                        }
                    }
                }));
    }

    /** 구독 주소 > 화면 비교용 지문 (JS 가 같은 방식으로 계산: SHA-256 16진 앞 16자) */
    public static String toEndpointFingerprint(String endpoint) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(endpoint.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, ENDPOINT_FINGERPRINT_LENGTH);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }

    private static void validateKeys(String p256dhKey, String authSecret) {
        if (p256dhKey == null || authSecret == null) {
            throw new CustomException(ErrorCode.OPERATOR_ALERT_SUBSCRIPTION_INVALID);
        }
        try {
            WebPushKeyCodec.toPublicKey(WebPushKeyCodec.fromBase64Url(p256dhKey));
            if (WebPushKeyCodec.fromBase64Url(authSecret).length != AUTH_SECRET_LENGTH) {
                throw new CustomException(ErrorCode.OPERATOR_ALERT_SUBSCRIPTION_INVALID);
            }
        } catch (IllegalArgumentException exception) {
            throw new CustomException(ErrorCode.OPERATOR_ALERT_SUBSCRIPTION_INVALID);
        }
    }

    // 화면이 보낸 기기 이름 정리 (제어문자 > 공백, 앞뒤 공백 제거, 빈 값은 기본 이름, 길이는 엔티티가 자름)
    private static String toSafeDeviceLabel(String deviceLabel) {
        String cleaned = deviceLabel == null ? "" : deviceLabel.replaceAll("\\p{Cntrl}", " ").strip();
        return cleaned.isEmpty() ? DEFAULT_DEVICE_LABEL : cleaned;
    }

    private static String toHost(String endpoint) {
        String host = URI.create(endpoint).getHost();
        return host == null ? "" : host;
    }

    private static OperatorAlertDeviceRow toRow(OperatorAlertSubscription subscription) {
        Instant registeredAt = subscription.getCreatedAt() == null
                ? null
                : subscription.getCreatedAt().atZone(BASE_ENTITY_ZONE).toInstant();
        return new OperatorAlertDeviceRow(subscription.getId(), subscription.getAdminUsername(),
                subscription.getDeviceLabel(), toHost(subscription.getEndpoint()),
                toEndpointFingerprint(subscription.getEndpoint()), registeredAt, subscription.getLastSuccessAt(),
                subscription.getLastFailureAt(), subscription.getFailureCount());
    }
}
