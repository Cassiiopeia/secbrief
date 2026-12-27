package kr.suhsaechan.secbrief.application.operatoralert;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.application.health.HealthMonitorRegistry;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.text.TextTruncation;
import kr.suhsaechan.secbrief.operation.health.HealthIncident;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 운영자 알림 보내기: 보낼 항목 모으기(새 감지·지속·회복) > 한 시간 상한 확인 > 한 통으로 묶기 > 채널 전체 발송 > 기록
 * 알림 대상: 실제 오류 판정만 (예측·통계 판정은 화면 표시만, #293), 회복은 이상 알림을 보낸 기록에만
 * 과다 알림 방지 3개: 처음만 바로·이어지는 이상과 회복은 하루 1통(OperatorAlertSchedule), 한 판정의 항목은 1통으로, 한 시간 상한 넘으면 다음 판정으로 미룸
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OperatorAlertNotifier {

    // 누르면 열 관리자 화면
    public static final String OPEN_PATH = "/admin/health";
    // 알림 내용에 싣는 줄 수 (넘으면 "외 N건"), 한 줄 글자 수
    private static final int MAXIMUM_BODY_LINE_COUNT = 5;
    private static final int MAXIMUM_LINE_LENGTH = 120;
    // operator_alert_dispatch.title 열 길이
    private static final int MAXIMUM_TITLE_LENGTH = 100;
    private static final String TEST_TITLE = "시큐브리프 운영자 시험 알림";
    private static final String TEST_BODY = "운영자 알림을 받을 수 있어요.";

    private final OperatorAlertDispatchRecorder operatorAlertDispatchRecorder;
    private final List<OperatorAlertChannel> operatorAlertChannels;
    private final HealthMonitorRegistry healthMonitorRegistry;
    private final SystemConfigService systemConfigService;
    private final AdminAuditService adminAuditService;
    private final Clock clock;

    /** 판정 틱 끝에 부름 (설정에서 끄면 쉼: 항목은 다음에 켤 때 보냄) */
    public void notifyDueAlerts(Instant now) {
        if (!systemConfigService.getBoolean(ConfigKey.OPERATOR_ALERT_ENABLED)) {
            return;
        }
        // 새 감지 + 하루 묶음에 담을 이어지는 이상 (알림 대상만)
        List<HealthIncident> dueIncidents = new ArrayList<>(operatorAlertDispatchRecorder.findDueIncidents(now).stream()
                .filter(incident -> incident.isOperatorAlertTarget()
                        && healthMonitorRegistry.isOperatorAlertTarget(incident.getMonitorCode()))
                .toList());
        // 회복: 이상 알림을 보낸 기록 중 알림 대상 감시만 (모든 채널 / 조용히 기록 채널만)
        Map<Boolean, List<HealthIncident>> recoveredByIsAnnounced = operatorAlertDispatchRecorder.findRecoveredIncidents().stream()
                .filter(incident -> healthMonitorRegistry.isOperatorAlertTarget(incident.getMonitorCode()))
                .filter(incident -> OperatorAlertSchedule.isRecoveryDue(incident, now))
                .collect(Collectors.partitioningBy(
                        incident -> healthMonitorRegistry.isRecoveryAlertTarget(incident.getMonitorCode())));
        sendQuietRecoveries(now, recoveredByIsAnnounced.get(false));
        List<HealthIncident> recoveredIncidents = recoveredByIsAnnounced.get(true);
        // 알리기 전에 회복한 항목: 지난 묶음 분이 있거나 어차피 보내는 알림이 있을 때 함께
        List<HealthIncident> recoveredBeforeAlert = operatorAlertDispatchRecorder.findRecoveredBeforeAlert(now).stream()
                .filter(incident -> healthMonitorRegistry.isOperatorAlertTarget(incident.getMonitorCode()))
                .toList();
        boolean isSendingAnyway = !dueIncidents.isEmpty() || !recoveredIncidents.isEmpty();
        if (isSendingAnyway || recoveredBeforeAlert.stream()
                .anyMatch(incident -> OperatorAlertSchedule.isDigestCarryOver(incident, now))) {
            dueIncidents.addAll(recoveredBeforeAlert);
        }
        if (dueIncidents.isEmpty() && recoveredIncidents.isEmpty()) {
            return;
        }
        long hourlyLimit = systemConfigService.getInt(ConfigKey.OPERATOR_ALERT_HOURLY_LIMIT);
        if (operatorAlertDispatchRecorder.countDispatchesInLastHour(now) >= hourlyLimit) {
            log.info("[operator alert] deferred, hourly limit reached : limit={}, due={}, recovered={}",
                    hourlyLimit, dueIncidents.size(), recoveredIncidents.size());
            return;
        }
        dueIncidents.sort(Comparator.comparing((HealthIncident incident) -> incident.getSeverity() != HealthSeverity.CRITICAL)
                .thenComparing(HealthIncident::getFirstSeenAt));
        OperatorAlertMessage message = composeMessage(dueIncidents, recoveredIncidents);
        // 회복이 담기면 남은 이상 건수 첨부 (관제소는 0건일 때만 해결 처리)
        if (!recoveredIncidents.isEmpty()) {
            message = message.withOpenCount(operatorAlertDispatchRecorder.countOpenIncidents());
        }
        OperatorAlertDeliveryResult deliveryResult = deliverToAllChannels(message);
        operatorAlertDispatchRecorder.recordDispatch(now, message, deliveryResult,
                dueIncidents.stream().map(HealthIncident::getId).toList(),
                recoveredIncidents.stream().map(HealthIncident::getId).toList(), false);
        log.info("[operator alert] dispatched : alerts={}, recovered={}, devices={}, success={}", dueIncidents.size(),
                recoveredIncidents.size(), deliveryResult.recipientCount(), deliveryResult.successCount());
    }

    // 폰 알림 없는 감시의 회복: 관제소에만 1통, 시간 상한에 세지 않음 (전달 실패면 다음 판정에 다시)
    private void sendQuietRecoveries(Instant now, List<HealthIncident> recoveredIncidents) {
        if (recoveredIncidents.isEmpty()) {
            return;
        }
        OperatorAlertMessage message = composeMessage(List.of(), recoveredIncidents)
                .withOpenCount(operatorAlertDispatchRecorder.countOpenIncidents());
        OperatorAlertDeliveryResult deliveryResult = deliverTo(message,
                operatorAlertChannels.stream().filter(OperatorAlertChannel::isQuietRecoveryTarget).toList());
        if (deliveryResult.successCount() > 0 || deliveryResult.recipientCount() == 0) {
            operatorAlertDispatchRecorder.markRecoveryNotified(
                    recoveredIncidents.stream().map(HealthIncident::getId).toList(), now);
        }
        log.info("[operator alert] quiet recovery : recovered={}, success={}", recoveredIncidents.size(),
                deliveryResult.successCount());
    }

    /** 시험 알림 (관리자 화면): 받는 기기가 없으면 OPERATOR_ALERT_NO_RECIPIENT */
    public OperatorAlertDeliveryResult sendTestAlert(String adminUsername) {
        OperatorAlertMessage message = new OperatorAlertMessage(TEST_TITLE, TEST_BODY, OPEN_PATH, 0, OperatorAlertLevel.INFO);
        OperatorAlertDeliveryResult deliveryResult = deliverToAllChannels(message);
        if (deliveryResult.recipientCount() == 0) {
            throw new CustomException(ErrorCode.OPERATOR_ALERT_NO_RECIPIENT);
        }
        operatorAlertDispatchRecorder.recordDispatch(clock.instant(), message, deliveryResult, List.of(), List.of(), true);
        adminAuditService.record(adminUsername, AdminAuditAction.OPERATOR_ALERT_TEST_SEND, null,
                "devices=" + deliveryResult.recipientCount() + ", success=" + deliveryResult.successCount());
        return deliveryResult;
    }

    // 채널마다 발송 (한 채널 예외가 다른 채널을 막지 않음)
    private OperatorAlertDeliveryResult deliverToAllChannels(OperatorAlertMessage message) {
        return deliverTo(message, operatorAlertChannels);
    }

    private OperatorAlertDeliveryResult deliverTo(OperatorAlertMessage message, List<OperatorAlertChannel> channels) {
        OperatorAlertDeliveryResult totalResult = OperatorAlertDeliveryResult.NO_RECIPIENT;
        for (OperatorAlertChannel channel : channels) {
            try {
                totalResult = totalResult.plus(channel.deliver(message));
            } catch (RuntimeException exception) {
                log.warn("[operator alert] channel failed 500 : channel={}, cause={}", channel.channelCode(),
                        exception.getClass().getSimpleName());
            }
        }
        return totalResult;
    }

    /**
     * 묶음 1통: 제목 "운영 이상 N건 · 회복 M건 · 감시 이름: 대상", 내용은 심각한 것부터 "대상 · 감시 항목: 요약" 5줄 + 외 N건
     */
    OperatorAlertMessage composeMessage(List<HealthIncident> dueIncidents, List<HealthIncident> recoveredIncidents) {
        List<String> lines = new ArrayList<>();
        dueIncidents.forEach(incident -> lines.add((incident.getSeverity() == HealthSeverity.CRITICAL ? "[심각] " : "")
                + incident.getTargetLabel() + " · " + healthMonitorRegistry.labelOf(incident.getMonitorCode()) + ": "
                + incident.getSummary() + (incident.isActive() ? "" : " (스스로 회복)")));
        recoveredIncidents.forEach(incident -> lines.add(incident.getTargetLabel() + " · "
                + healthMonitorRegistry.labelOf(incident.getMonitorCode()) + ": 회복했어요"));
        List<String> shownLines = lines.stream().limit(MAXIMUM_BODY_LINE_COUNT)
                .map(line -> TextTruncation.truncateKeepingSurrogatePairs(line, MAXIMUM_LINE_LENGTH))
                .collect(Collectors.toCollection(ArrayList::new));
        if (lines.size() > MAXIMUM_BODY_LINE_COUNT) {
            shownLines.add("외 " + (lines.size() - MAXIMUM_BODY_LINE_COUNT) + "건");
        }
        return new OperatorAlertMessage(toTitle(dueIncidents, recoveredIncidents), String.join("\n", shownLines),
                OPEN_PATH, dueIncidents.size() + recoveredIncidents.size(), toLevel(dueIncidents));
    }

    // 새 감지 중 심각이 있으면 심각, 새 감지가 있으면 주의, 회복만이면 안내
    private static OperatorAlertLevel toLevel(List<HealthIncident> dueIncidents) {
        if (dueIncidents.isEmpty()) {
            return OperatorAlertLevel.INFO;
        }
        return dueIncidents.stream().anyMatch(incident -> incident.getSeverity() == HealthSeverity.CRITICAL)
                ? OperatorAlertLevel.CRITICAL : OperatorAlertLevel.WARNING;
    }

    // "운영 이상 N건 · 감시 이름: 대상 외 M건" (앞머리 "운영 이상"·"운영 회복 N건" 은 관제소가 해결 처리에 읽음)
    private String toTitle(List<HealthIncident> dueIncidents, List<HealthIncident> recoveredIncidents) {
        HealthIncident leadIncident = dueIncidents.isEmpty() ? recoveredIncidents.get(0) : dueIncidents.get(0);
        int otherCount = dueIncidents.size() + recoveredIncidents.size() - 1;
        String countText = dueIncidents.isEmpty() ? "운영 회복 " + recoveredIncidents.size() + "건"
                : "운영 이상 " + dueIncidents.size() + "건"
                        + (recoveredIncidents.isEmpty() ? "" : " · 회복 " + recoveredIncidents.size() + "건");
        String title = countText + " · " + healthMonitorRegistry.labelOf(leadIncident.getMonitorCode()) + ": "
                + leadIncident.getTargetLabel() + (otherCount > 0 ? " 외 " + otherCount + "건" : "");
        return TextTruncation.truncateKeepingSurrogatePairs(title, MAXIMUM_TITLE_LENGTH);
    }
}
