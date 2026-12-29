package kr.suhsaechan.secbrief.application.notification;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.member.entity.HeldPush;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.entity.PushTicket;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSendStatus;
import kr.suhsaechan.secbrief.member.repository.HeldPushRepository;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import kr.suhsaechan.secbrief.member.repository.PushTicketRepository;
import kr.suhsaechan.secbrief.member.service.PushDeviceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 푸시 발송 결과 기록 공통 (긴급 알림·공지·방해 금지 모음·아침 요약): 티켓 저장, 무효 기기 삭제, 보류 저장, 알림함 발송 시각, 일별 발송 건수, 기록별 기기 수
 * 호출부 트랜잭션에 합류 (없으면 메서드마다 새로)
 */
@Component
@RequiredArgsConstructor
public class PushDeliveryRecorder {

    // 보류·재발송 대기 1건의 발송 시도 상한과 보관 기한
    private static final int MAXIMUM_FAILED_COUNT = 5;
    private static final Duration MAXIMUM_HELD_AGE = Duration.ofHours(48);

    private final PushDeviceRepository pushDeviceRepository;
    private final PushTicketRepository pushTicketRepository;
    private final HeldPushRepository heldPushRepository;
    private final NotificationRepository notificationRepository;
    private final PushDeviceService pushDeviceService;
    // 관리자 알림 기록 화면의 일별 발송 결과 (기기 1대 = 1건, 메모리에 더하고 주기 저장)
    private final ApiUsageCounter apiUsageCounter;

    /**
     * 계정 알림 발송 결과 (성공한 것이 하나도 없이 실패: 알림함 기록을 지우고 false > 다음 틱에 다시)
     * 그 밖: 결과, 방해 금지 보류, 재시도, 집계, 푸시 시각 기록 후 true
     */
    @Transactional
    public boolean recordAccountDelivery(List<PushDelivery> pushDeliveries, PushDeliveryPlan deliveryPlan,
                                         List<PushSendOutcome> outcomes, Instant sentAt) {
        List<Long> notificationIds = pushDeliveries.stream().map(delivery -> delivery.pushContent().notificationId()).toList();
        boolean isAccepted = countByStatus(outcomes, PushSendStatus.ACCEPTED) > 0;
        if (!isAccepted && countByStatus(outcomes, PushSendStatus.FAILED) > 0) {
            notificationRepository.deleteAllByIdInBatch(notificationIds);
            deleteUnregisteredDevices(outcomes);
            return false;
        }
        recordOutcomes(outcomes, deliveryPlan.deviceIdByPushToken(), sentAt);
        holdDeliveries(deliveryPlan.heldDeliveries(), sentAt);
        queueRetries(deliveryPlan, outcomes, sentAt);
        addDeliveryCounts(toPlanTally(deliveryPlan, outcomes));
        if (isAccepted) {
            markPushed(notificationIds, sentAt);
        }
        return true;
    }

    /**
     * 발송 결과 반영: 접수된 건 티켓 저장 > 무효 토큰 기기 삭제
     * deviceIdByPushToken: 이번에 보낸 기기 (토큰 > 기기 번호)
     */
    @Transactional
    public void recordOutcomes(List<PushSendOutcome> outcomes, Map<String, Long> deviceIdByPushToken, Instant sentAt) {
        countOutcomes(outcomes);
        // 발송 중 삭제된 기기는 티켓을 남기지 않음 (FK 위반으로 기록 전체가 취소돼 다시 보내는 것 방지)
        Set<Long> existingDeviceIds = findExistingDeviceIds(deviceIdByPushToken.values());
        pushTicketRepository.saveAll(outcomes.stream()
                .filter(outcome -> outcome.status() == PushSendStatus.ACCEPTED)
                .filter(outcome -> existingDeviceIds.contains(deviceIdByPushToken.get(outcome.pushToken())))
                .map(outcome -> PushTicket.create(
                        pushDeviceRepository.getReferenceById(deviceIdByPushToken.get(outcome.pushToken())),
                        outcome.ticketId(), sentAt))
                .toList());
        deleteUnregisteredDevices(outcomes);
    }

    /**
     * 무효 토큰 기기만 삭제 (발송이 전부 실패해 다음에 다시 보낼 때)
     */
    @Transactional
    public int deleteUnregisteredDevices(List<PushSendOutcome> outcomes) {
        return pushDeviceService.deleteByPushTokens(outcomes.stream()
                .filter(outcome -> outcome.status() == PushSendStatus.DEVICE_NOT_REGISTERED)
                .map(PushSendOutcome::pushToken)
                .toList());
    }

    /**
     * 방해 금지 시간이라 보류한 글 저장 (끝나면 보냄)
     */
    @Transactional
    public void holdDeliveries(List<PushDelivery> heldDeliveries, Instant heldAt) {
        heldDeliveries.forEach(heldDelivery -> apiUsageCounter.increment(ApiUsageGroup.PUSH_HELD));
        saveHeldPushes(heldDeliveries, heldAt);
    }

    private void saveHeldPushes(List<PushDelivery> heldDeliveries, Instant heldAt) {
        Set<Long> existingDeviceIds = findExistingDeviceIds(heldDeliveries.stream()
                .map(heldDelivery -> heldDelivery.pushDevice().getId())
                .toList());
        heldPushRepository.saveAll(heldDeliveries.stream()
                .filter(heldDelivery -> existingDeviceIds.contains(heldDelivery.pushDevice().getId()))
                .map(heldDelivery -> HeldPush.create(heldDelivery.pushDevice(),
                        heldDelivery.pushContent().notificationId(), heldDelivery.pushContent().notificationKind(),
                        heldDelivery.pushContent().title(), heldDelivery.pushContent().body(),
                        heldDelivery.pushContent().articleId(), heldDelivery.pushContent().articleCount(), heldAt))
                .toList());
    }

    /**
     * 실패한 기기만 다시 보낼 대기 (보류분과 같은 대기열, 다음 틱)
     */
    @Transactional
    public void queueRetries(PushDeliveryPlan deliveryPlan, List<PushSendOutcome> outcomes, Instant failedAt) {
        saveHeldPushes(deliveryPlan.toFailedDeliveries(outcomes), failedAt);
    }

    /**
     * 알림함 기록에 처음 보낸 시각 표시 (이미 있으면 그대로)
     */
    @Transactional
    public void markPushed(Collection<Long> notificationIds, Instant pushedAt) {
        notificationRepository.findAllById(notificationIds).forEach(notification -> notification.markPushed(pushedAt));
    }

    /**
     * 보류분 발송 결과 반영: 티켓·무효 기기 > 기록별 기기 수 > 보낸 보류분 삭제 > 알림함 기록 발송 시각
     * notificationIdsByPushToken: 토큰 > 그 메시지에 담긴 보류분의 기록 번호 (모음이면 여러 개)
     */
    @Transactional
    public void recordHeldPushesSent(List<PushSendOutcome> outcomes, Map<String, Long> deviceIdByPushToken,
                                     Map<String, List<Long>> notificationIdsByPushToken, List<HeldPush> sentHeldPushes,
                                     List<HeldPush> failedHeldPushes, Instant sentAt) {
        dropExhausted(failedHeldPushes, sentAt);
        recordOutcomes(outcomes, deviceIdByPushToken, sentAt);
        // 대상은 보류할 때 셌고, 실패한 보류분은 남아 다음 틱에 다시 보냄
        addDeliveryCounts(new NotificationDeliveryTally().addOutcomes(outcomes, notificationIdsByPushToken::get, false, false));
        heldPushRepository.deleteAllByIdInBatch(sentHeldPushes.stream().map(HeldPush::getId).toList());
        markPushed(sentHeldPushes.stream().map(HeldPush::getNotificationId).distinct().toList(), sentAt);
    }

    /**
     * 기록별 받은 기기 수 더하기 (#148, 없는 기록은 건너뜀)
     */
    @Transactional
    public void addDeliveryCounts(NotificationDeliveryTally tally) {
        tally.getCountsByNotificationId().forEach((notificationId, counts) -> notificationRepository.addDeliveryCounts(
                notificationId, counts.getTargetCount(), counts.getAcceptedCount(), counts.getFailedCount(),
                counts.getUnregisteredCount()));
    }

    /**
     * 처음 보내는 발송 계획의 기기 수 (#148): 지금 보낸 기기 결과 + 보류한 기기 (긴급 알림·공지 공통)
     */
    public static NotificationDeliveryTally toPlanTally(PushDeliveryPlan deliveryPlan, List<PushSendOutcome> outcomes) {
        NotificationDeliveryTally tally = new NotificationDeliveryTally().addOutcomes(outcomes,
                pushToken -> {
                    Long notificationId = deliveryPlan.notificationIdByPushToken().get(pushToken);
                    return notificationId == null ? null : List.of(notificationId);
                }, true, true);
        deliveryPlan.heldDeliveries().forEach(heldDelivery -> tally.addHeldTarget(heldDelivery.pushContent().notificationId()));
        return tally;
    }

    /**
     * 지금도 남아 있는 기기 번호 (발송 호출 동안 삭제된 기기를 거르는 용도)
     */
    public Set<Long> findExistingDeviceIds(Collection<Long> deviceIds) {
        return pushDeviceRepository.findAllById(deviceIds).stream()
                .map(PushDevice::getId)
                .collect(Collectors.toSet());
    }

    // 실패한 보류분: 실패 횟수 +1 > 상한·기한을 넘으면 버림 (계속 실패하는 기기가 한 틱 분량을 차지하지 않게)
    private void dropExhausted(List<HeldPush> failedHeldPushes, Instant now) {
        if (failedHeldPushes.isEmpty()) {
            return;
        }
        List<Long> heldPushIds = failedHeldPushes.stream().map(HeldPush::getId).toList();
        heldPushRepository.increaseFailedCount(heldPushIds);
        heldPushRepository.deleteExhausted(heldPushIds, MAXIMUM_FAILED_COUNT, now.minus(MAXIMUM_HELD_AGE));
    }

    // 발송 결과 > 일별 건수 (접수 / 무효 기기 / 실패)
    private void countOutcomes(List<PushSendOutcome> outcomes) {
        for (PushSendOutcome outcome : outcomes) {
            apiUsageCounter.increment(switch (outcome.status()) {
                case ACCEPTED -> ApiUsageGroup.PUSH_ACCEPTED;
                case DEVICE_NOT_REGISTERED -> ApiUsageGroup.PUSH_DEVICE_UNREGISTERED;
                case FAILED -> ApiUsageGroup.PUSH_FAILED;
            });
        }
    }

    public static int countByStatus(List<PushSendOutcome> outcomes, PushSendStatus status) {
        return (int) outcomes.stream().filter(outcome -> outcome.status() == status).count();
    }
}
