package kr.suhsaechan.secbrief.web.admin.controller;

import java.security.Principal;
import kr.suhsaechan.secbrief.application.admin.health.AdminSourceHealthService;
import kr.suhsaechan.secbrief.application.health.HealthCheckRuleService;
import kr.suhsaechan.secbrief.application.health.source.SourceHealthMonitor;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.web.admin.support.AdminFlash;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 출처 상태 (#167): 최근 14일 그래프, 요일별 기준선, 감시 항목별 지금 판정, 출처별 기준 조정(켜기·기준값), 감지 기록
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AdminSourceHealthController {

    private static final String SOURCE_HEALTH_VIEW = "admin/source-health";

    private final AdminSourceHealthService adminSourceHealthService;
    private final HealthCheckRuleService healthCheckRuleService;

    @GetMapping("/admin/sources/{sourceCode}/health")
    public String showSourceHealth(@PathVariable String sourceCode, Model model) {
        model.addAttribute("detail", adminSourceHealthService.loadDetail(sourceCode));
        return SOURCE_HEALTH_VIEW;
    }

    /**
     * 기준 조정: 켜기·기준값(빈 값 = 기본값) 저장 > 바뀌었으면 관리자 기록 > 화면으로
     * enabled: 켜짐이면 true (꺼진 체크 상자는 값이 오지 않음)
     */
    @PostMapping("/admin/sources/{sourceCode}/health/rules/{monitorCode}")
    public String updateRule(@PathVariable String sourceCode, @PathVariable String monitorCode,
                             @RequestParam(name = "enabled", defaultValue = "false") boolean isEnabled,
                             @RequestParam(required = false) String threshold, Principal principal,
                             RedirectAttributes redirectAttributes) {
        try {
            boolean isChanged = healthCheckRuleService.updateRule(monitorCode, sourceCode, isEnabled, threshold,
                    principal.getName());
            AdminFlash.addMessage(redirectAttributes, isChanged ? "기준을 저장했어요. 다음 판정부터 써요" : "기준이 그대로예요");
        } catch (CustomException exception) {
            log.warn("[admin source health] rule rejected {} : code={}, monitor={}",
                    exception.getErrorCode().getStatus().value(), exception.getErrorCode().name(), monitorCode);
            AdminFlash.addError(redirectAttributes, exception.getErrorCode());
        }
        return "redirect:" + SourceHealthMonitor.toSourceHealthPath(sourceCode);
    }
}
