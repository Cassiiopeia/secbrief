package kr.suhsaechan.secbrief.web.admin.controller;

import java.security.Principal;
import java.util.Arrays;
import java.util.List;
import kr.suhsaechan.secbrief.application.admin.health.AdminHealthService;
import kr.suhsaechan.secbrief.application.health.HealthAlertHandler;
import kr.suhsaechan.secbrief.application.health.HealthMuteDuration;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertDeliveryResult;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertDeviceRow;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertKeyService;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertNotifier;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertSubscriptionService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import kr.suhsaechan.secbrief.operation.health.HealthAlert;
import kr.suhsaechan.secbrief.operation.health.HealthAlertStatus;
import kr.suhsaechan.secbrief.web.admin.support.AdminFlash;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 이상 감지 (#167): 상태별 감지 항목(확인·무시), 운영자 알림 기기(이 브라우저 등록·해제·시험 알림), 최근 보낸 알림, 감시 항목 안내
 * 기기 등록은 화면 스크립트가 JSON 으로 부름 (서버 키 받기 > 브라우저 구독 > 등록)
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AdminHealthController {

    public static final String HEALTH_PATH = "/admin/health";
    private static final String HEALTH_VIEW = "admin/health";
    private static final String DEVICES_PATH = HEALTH_PATH + "/operator-alert/devices";

    private final AdminHealthService adminHealthService;
    private final HealthAlertHandler healthAlertHandler;
    private final OperatorAlertKeyService operatorAlertKeyService;
    private final OperatorAlertSubscriptionService operatorAlertSubscriptionService;
    private final OperatorAlertNotifier operatorAlertNotifier;

    @GetMapping(HEALTH_PATH)
    public String showHealth(@RequestParam(required = false) String status, Model model) {
        HealthAlertStatus selectedStatus = Arrays.stream(HealthAlertStatus.values())
                .filter(value -> value.name().equals(status))
                .findFirst()
                .orElse(HealthAlertStatus.PENDING);
        model.addAttribute("overview", adminHealthService.loadOverview(selectedStatus));
        model.addAttribute("muteDurations", List.of(HealthMuteDuration.values()));
        return HEALTH_VIEW;
    }

    @PostMapping(HEALTH_PATH + "/alerts/{alertId}/acknowledge")
    public String acknowledgeAlert(@PathVariable long alertId, @RequestParam(required = false) String status,
                                   Principal principal, RedirectAttributes redirectAttributes) {
        try {
            HealthAlert alert = healthAlertHandler.acknowledge(alertId, principal.getName());
            AdminFlash.addMessage(redirectAttributes, alert.getTargetLabel() + " 항목을 확인했어요. 회복하면 알려 드려요");
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "acknowledge");
        }
        return redirectToStatus(status);
    }

    @PostMapping(HEALTH_PATH + "/alerts/{alertId}/ignore")
    public String ignoreAlert(@PathVariable long alertId, @RequestParam(required = false) String muteDuration,
                              @RequestParam(required = false) String status, Principal principal,
                              RedirectAttributes redirectAttributes) {
        try {
            HealthMuteDuration selectedDuration = HealthMuteDuration.fromParameter(muteDuration)
                    .orElseThrow(() -> new CustomException(ErrorCode.HEALTH_MUTE_DURATION_INVALID));
            HealthAlert alert = healthAlertHandler.ignore(alertId, selectedDuration, principal.getName());
            AdminFlash.addMessage(redirectAttributes,
                    alert.getTargetLabel() + " 항목을 " + selectedDuration.getLabel() + " 동안 무시해요");
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "ignore");
        }
        return redirectToStatus(status);
    }

    /** 서버 공개키 (없으면 만듦): 브라우저 구독에 씀 */
    @GetMapping(HEALTH_PATH + "/operator-alert/key")
    @ResponseBody
    public ApiResponse<OperatorAlertKeyResponse> findOperatorAlertKey() {
        return ApiResponse.of(new OperatorAlertKeyResponse(operatorAlertKeyService.findOrCreateKeyPair().publicKeyBase64Url()));
    }

    /** 이 브라우저 등록 (같은 구독 주소면 갱신) */
    @PostMapping(DEVICES_PATH)
    @ResponseBody
    public ApiResponse<OperatorAlertDeviceRow> registerDevice(@RequestBody OperatorAlertDeviceRequest request,
                                                              Principal principal) {
        return ApiResponse.of(operatorAlertSubscriptionService.register(principal.getName(), request.endpoint(),
                request.p256dhKey(), request.authSecret(), request.deviceLabel()));
    }

    @PostMapping(DEVICES_PATH + "/{subscriptionId}/remove")
    public String removeDevice(@PathVariable long subscriptionId, Principal principal, RedirectAttributes redirectAttributes) {
        try {
            operatorAlertSubscriptionService.remove(subscriptionId, principal.getName());
            AdminFlash.addMessage(redirectAttributes, "알림 기기를 해제했어요");
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "device remove");
        }
        return "redirect:" + HEALTH_PATH;
    }

    @PostMapping(HEALTH_PATH + "/operator-alert/test")
    public String sendTestAlert(Principal principal, RedirectAttributes redirectAttributes) {
        try {
            OperatorAlertDeliveryResult deliveryResult = operatorAlertNotifier.sendTestAlert(principal.getName());
            AdminFlash.addMessage(redirectAttributes, "시험 알림을 기기 " + deliveryResult.recipientCount() + "대 중 "
                    + deliveryResult.successCount() + "대에 보냈어요");
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "test send");
        }
        return "redirect:" + HEALTH_PATH;
    }

    private static String redirectToStatus(String status) {
        boolean isKnownStatus = Arrays.stream(HealthAlertStatus.values()).anyMatch(value -> value.name().equals(status));
        return "redirect:" + HEALTH_PATH + (isKnownStatus ? "?status=" + status : "");
    }

    private static void rejectWith(CustomException exception, RedirectAttributes redirectAttributes, String action) {
        log.warn("[admin health] {} rejected {} : code={}", action, exception.getErrorCode().getStatus().value(),
                exception.getErrorCode().name());
        AdminFlash.addError(redirectAttributes, exception.getErrorCode());
    }

    /** 서버 공개키 (P-256 비압축 65바이트, base64url) */
    public record OperatorAlertKeyResponse(String publicKey) {
    }

    /** 브라우저 구독 값: 주소, 브라우저 공개키·인증값 (PushSubscription.keys), 기기 이름 (화면이 만든 "Chrome · macOS") */
    public record OperatorAlertDeviceRequest(String endpoint, String p256dhKey, String authSecret, String deviceLabel) {
    }
}
