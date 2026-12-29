package kr.suhsaechan.secbrief.application.notification;

import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.member.push.PushSendStatus;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import java.util.Objects;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.member.push.PushMessage;

/**
 * 발송 계획: 지금 보낼 메시지(+ 토큰 > 기기 번호, 토큰 > 알림함 기록 번호), 방해 금지 시간이라 보류할 글
 */
public record PushDeliveryPlan(List<PushMessage> pushMessages, Map<String, Long> deviceIdByPushToken,
                               Map<String, Long> notificationIdByPushToken, List<PushDelivery> heldDeliveries,
                               Map<String, PushDelivery> sentDeliveryByPushToken) {

    /**
     * 기기별 글 > 계획: 그 기기 시간대로 방해 금지 시간 안이면 보류, 아니면 지금 보냄 (KEV 도 예외 없음)
     */
    public static PushDeliveryPlan of(List<PushDelivery> pushDeliveries, Instant now) {
        List<PushMessage> pushMessages = new ArrayList<>();
        Map<String, Long> deviceIdByPushToken = new HashMap<>();
        Map<String, Long> notificationIdByPushToken = new HashMap<>();
        List<PushDelivery> heldDeliveries = new ArrayList<>();
        Map<String, PushDelivery> sentDeliveryByPushToken = new HashMap<>();
        for (PushDelivery pushDelivery : pushDeliveries) {
            if (pushDelivery.pushDevice().getQuietHours().isActiveAt(now)) {
                heldDeliveries.add(pushDelivery);
                continue;
            }
            String pushToken = pushDelivery.pushDevice().getPushToken();
            sentDeliveryByPushToken.put(pushToken, pushDelivery);
            deviceIdByPushToken.put(pushToken, pushDelivery.pushDevice().getId());
            notificationIdByPushToken.put(pushToken, pushDelivery.pushContent().notificationId());
            pushMessages.add(pushDelivery.pushContent().toPushMessage(pushToken));
        }
        return new PushDeliveryPlan(pushMessages, deviceIdByPushToken, notificationIdByPushToken, heldDeliveries,
                sentDeliveryByPushToken);
    }

    /** 지금 보낼 메시지가 있으면 발송 */
    public List<PushSendOutcome> sendWith(PushSender pushSender) {
        return pushMessages.isEmpty() ? List.of() : pushSender.send(pushMessages);
    }

    /** 보냈지만 실패한 글 (무효 기기 제외) */
    public List<PushDelivery> toFailedDeliveries(List<PushSendOutcome> outcomes) {
        return outcomes.stream()
                .filter(outcome -> outcome.status() == PushSendStatus.FAILED)
                .map(outcome -> sentDeliveryByPushToken.get(outcome.pushToken()))
                .filter(Objects::nonNull)
                .toList();
    }
}
