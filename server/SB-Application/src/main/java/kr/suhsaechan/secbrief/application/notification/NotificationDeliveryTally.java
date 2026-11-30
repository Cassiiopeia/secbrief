package kr.suhsaechan.secbrief.application.notification;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSendStatus;
import lombok.Getter;

/**
 * 알림 기록별 기기 수 모으기 (#148): 기록 번호 > 대상·접수·실패·무효 (발송 경로 4곳 공통, 저장은 PushDeliveryRecorder.addDeliveryCounts)
 * 대상 = 지금 보낸 기기 + 보류한 기기, 보류분을 나중에 보낼 때는 대상을 다시 세지 않음
 */
public final class NotificationDeliveryTally {

    private final Map<Long, DeviceCounts> countsByNotificationId = new LinkedHashMap<>();

    /** 보류한 기기 (대상만 +1) */
    public NotificationDeliveryTally addHeldTarget(long notificationId) {
        countsOf(notificationId).targetCount++;
        return this;
    }

    /**
     * 발송 결과 반영: 결과 1건 = 그 토큰 메시지에 담긴 기록마다 기기 1대
     * isCountingTarget: 대상도 +1 (처음 보내는 경로), isCountingFailed: 실패도 +1 (보류분 실패는 다시 보내 세지 않음)
     */
    public NotificationDeliveryTally addOutcomes(List<PushSendOutcome> outcomes,
                                                 Function<String, Collection<Long>> notificationIdsByPushToken,
                                                 boolean isCountingTarget, boolean isCountingFailed) {
        for (PushSendOutcome outcome : outcomes) {
            Collection<Long> notificationIds = notificationIdsByPushToken.apply(outcome.pushToken());
            if (notificationIds == null) {
                continue;
            }
            for (Long notificationId : notificationIds) {
                DeviceCounts counts = countsOf(notificationId);
                if (isCountingTarget) {
                    counts.targetCount++;
                }
                if (outcome.status() == PushSendStatus.ACCEPTED) {
                    counts.acceptedCount++;
                } else if (outcome.status() == PushSendStatus.DEVICE_NOT_REGISTERED) {
                    counts.unregisteredCount++;
                } else if (isCountingFailed) {
                    counts.failedCount++;
                }
            }
        }
        return this;
    }

    public boolean isEmpty() {
        return countsByNotificationId.isEmpty();
    }

    /** 기록 번호 > 더할 수 (모은 순서) */
    public Map<Long, DeviceCounts> getCountsByNotificationId() {
        return Map.copyOf(countsByNotificationId);
    }

    private DeviceCounts countsOf(long notificationId) {
        return countsByNotificationId.computeIfAbsent(notificationId, id -> new DeviceCounts());
    }

    /** 기록 1건에 더할 기기 수 4개 */
    @Getter
    public static final class DeviceCounts {

        private int targetCount;
        private int acceptedCount;
        private int failedCount;
        private int unregisteredCount;
    }
}
