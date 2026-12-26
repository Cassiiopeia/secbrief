package kr.suhsaechan.secbrief.application.paper;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.application.notification.NotificationDeliveryTally;
import kr.suhsaechan.secbrief.application.notification.PushDeliveryRecorder;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSendStatus;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 논문 묶음 기록 (#193): 기기 전용 PAPER_DIGEST 기록 저장, 담을 논문이 없는 기기는 이번 주 보냄 표시만,
 * 발송 결과 반영(접수: 이번 주 보냄·발송 시각, 실패: 기록 삭제 > 다음 틱에 다시, 무효 토큰: 기기 삭제)
 */
@Component
@RequiredArgsConstructor
public class PaperDigestRecorder {

    private final NotificationRepository notificationRepository;
    private final PushDeviceRepository pushDeviceRepository;
    private final PushDeliveryRecorder pushDeliveryRecorder;

    @Transactional
    public Notification saveDigestNotification(long pushDeviceId, String title, String body, List<Long> paperIds, Instant createdAt) {
        return NotificationRepository.saveForDevice(notificationRepository, Notification.createPaperDigest(pushDeviceId, title, body, paperIds, createdAt));
    }

    /** 담을 논문이 없는 기기: 알림 없이 이번 주 보냄 표시 (틱마다 다시 고르지 않게) */
    @Transactional
    public void markSentWithoutPapers(Map<Long, LocalDate> deliveryDateByDeviceId) {
        pushDeviceRepository.findAllById(deliveryDateByDeviceId.keySet())
                .forEach(pushDevice -> pushDevice.markPaperDigestSent(deliveryDateByDeviceId.get(pushDevice.getId())));
    }

    @Transactional
    public void recordOutcomes(List<PushSendOutcome> outcomes, Map<String, PaperDigestDelivery> deliveryByPushToken,
                               Instant sentAt) {
        Map<String, Long> deviceIdByPushToken = new HashMap<>();
        deliveryByPushToken.forEach((pushToken, delivery) -> deviceIdByPushToken.put(pushToken, delivery.pushDeviceId()));
        pushDeliveryRecorder.recordOutcomes(outcomes, deviceIdByPushToken, sentAt);
        pushDeliveryRecorder.addDeliveryCounts(new NotificationDeliveryTally().addOutcomes(outcomes, pushToken -> {
            PaperDigestDelivery delivery = deliveryByPushToken.get(pushToken);
            return delivery == null ? null : List.of(delivery.notificationId());
        }, true, true));
        for (PushSendOutcome outcome : outcomes) {
            PaperDigestDelivery delivery = deliveryByPushToken.get(outcome.pushToken());
            if (delivery == null) {
                continue;
            }
            if (outcome.status() == PushSendStatus.ACCEPTED) {
                pushDeviceRepository.findById(delivery.pushDeviceId()).ifPresent(pushDevice -> pushDevice.markPaperDigestSent(delivery.deliveryDate()));
                pushDeliveryRecorder.markPushed(List.of(delivery.notificationId()), sentAt);
            } else if (outcome.status() == PushSendStatus.FAILED) {
                notificationRepository.deleteById(delivery.notificationId());
            }
        }
    }

    /** 기기 1대에 보낸 논문 묶음: 기기, 기록 번호, 회차 날짜 */
    public record PaperDigestDelivery(long pushDeviceId, long notificationId, LocalDate deliveryDate) {
    }
}
