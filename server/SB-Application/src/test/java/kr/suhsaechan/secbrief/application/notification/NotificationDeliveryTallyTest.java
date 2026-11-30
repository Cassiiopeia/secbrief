package kr.suhsaechan.secbrief.application.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.application.notification.NotificationDeliveryTally.DeviceCounts;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import org.junit.jupiter.api.Test;

/**
 * 기록별 받은 기기 수 모으기 (#148): 처음 보냄은 대상·실패도 셈, 보류분 보냄은 대상·실패를 세지 않음, 모음 1건 = 기록 여러 건
 */
class NotificationDeliveryTallyTest {

    @Test
    void countsTargetAcceptedFailedAndUnregisteredForFirstSend() {
        Map<String, List<Long>> notificationIdsByPushToken = Map.of("accepted", List.of(1L), "failed", List.of(1L),
                "gone", List.of(1L));
        NotificationDeliveryTally tally = new NotificationDeliveryTally()
                .addOutcomes(List.of(PushSendOutcome.accepted("accepted", "ticket"), PushSendOutcome.failed("failed"),
                        PushSendOutcome.deviceNotRegistered("gone"), PushSendOutcome.accepted("unknown", "ticket")),
                        notificationIdsByPushToken::get, true, true)
                .addHeldTarget(1L);

        DeviceCounts counts = tally.getCountsByNotificationId().get(1L);
        assertThat(List.of(counts.getTargetCount(), counts.getAcceptedCount(), counts.getFailedCount(),
                counts.getUnregisteredCount())).containsExactly(4, 1, 1, 1);
    }

    @Test
    void countsHeldDigestForEveryBundledRecordWithoutTargetOrFailure() {
        NotificationDeliveryTally tally = new NotificationDeliveryTally()
                .addOutcomes(List.of(PushSendOutcome.accepted("bundle", "ticket"), PushSendOutcome.failed("retry")),
                        Map.of("bundle", List.of(1L, 2L), "retry", List.of(3L))::get, false, false);

        assertThat(tally.getCountsByNotificationId()).containsOnlyKeys(1L, 2L, 3L);
        assertThat(tally.getCountsByNotificationId().values()).extracting(DeviceCounts::getTargetCount).containsOnly(0);
        assertThat(tally.getCountsByNotificationId().get(2L).getAcceptedCount()).isEqualTo(1);
        assertThat(tally.getCountsByNotificationId().get(3L).getFailedCount()).isZero();
    }
}
