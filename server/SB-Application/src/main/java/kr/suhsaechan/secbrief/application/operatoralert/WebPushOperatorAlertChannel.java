package kr.suhsaechan.secbrief.application.operatoralert;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import kr.suhsaechan.secbrief.operation.alert.OperatorAlertSubscription;
import kr.suhsaechan.secbrief.operation.alert.webpush.VapidKeyPair;
import kr.suhsaechan.secbrief.operation.alert.webpush.WebPushSendResult;
import kr.suhsaechan.secbrief.operation.alert.webpush.WebPushSender;
import kr.suhsaechan.secbrief.operation.alert.webpush.WebPushSubscriptionTarget;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 관리자 웹 알림 채널: 서버 키 읽기 > 등록한 브라우저마다 암호화 발송 > 결과 반영 (서버 키가 없으면 받는 기기 없음으로 봄)
 * 알림 내용(JSON): title, body, url(관리자 경로), tag(같은 tag 는 브라우저가 한 칸으로 바꿔 보여 줌)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebPushOperatorAlertChannel implements OperatorAlertChannel {

    private static final String CHANNEL_CODE = "WEB_PUSH";
    // 브라우저 알림 묶음 이름 (새 알림이 이전 알림 칸을 바꿈: 알림 센터에 쌓이지 않게)
    private static final String NOTIFICATION_TAG = "secbrief-operator-alert";

    private final OperatorAlertKeyService operatorAlertKeyService;
    private final OperatorAlertSubscriptionService operatorAlertSubscriptionService;
    private final WebPushSender webPushSender;
    private final ObjectMapper objectMapper;

    @Override
    public String channelCode() {
        return CHANNEL_CODE;
    }

    @Override
    public OperatorAlertDeliveryResult deliver(OperatorAlertMessage message) {
        List<OperatorAlertSubscription> subscriptions = operatorAlertSubscriptionService.findAllSubscriptions();
        if (subscriptions.isEmpty()) {
            return OperatorAlertDeliveryResult.NO_RECIPIENT;
        }
        Optional<VapidKeyPair> keyPair = operatorAlertKeyService.findKeyPair();
        if (keyPair.isEmpty()) {
            log.warn("[operator alert] web push skipped : key unavailable, devices={}", subscriptions.size());
            return new OperatorAlertDeliveryResult(subscriptions.size(), 0, subscriptions.size());
        }
        String payloadJson = toPayloadJson(message);
        Map<Long, WebPushSendResult> resultBySubscriptionId = new LinkedHashMap<>();
        for (OperatorAlertSubscription subscription : subscriptions) {
            resultBySubscriptionId.put(subscription.getId(), webPushSender.send(new WebPushSubscriptionTarget(
                    subscription.getEndpoint(), subscription.getP256dhKey(), subscription.getAuthSecret()),
                    payloadJson, keyPair.get()));
        }
        operatorAlertSubscriptionService.recordDeliveryResults(resultBySubscriptionId);
        int successCount = (int) resultBySubscriptionId.values().stream()
                .filter(result -> result == WebPushSendResult.DELIVERED).count();
        return new OperatorAlertDeliveryResult(subscriptions.size(), successCount, subscriptions.size() - successCount);
    }

    private String toPayloadJson(OperatorAlertMessage message) {
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("title", message.title());
        payload.put("body", message.body());
        payload.put("url", message.openPath());
        payload.put("tag", NOTIFICATION_TAG);
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("operator alert payload serialization failed", exception);
        }
    }
}
