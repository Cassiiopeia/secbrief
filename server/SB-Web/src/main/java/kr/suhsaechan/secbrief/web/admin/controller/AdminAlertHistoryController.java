package kr.suhsaechan.secbrief.web.admin.controller;

import java.util.Arrays;
import kr.suhsaechan.secbrief.application.admin.notification.AdminNotificationScope;
import kr.suhsaechan.secbrief.application.admin.notification.AdminNotificationService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.web.admin.support.AdminFlash;
import kr.suhsaechan.secbrief.web.admin.support.AdminPagination;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 알림 기록 (#70, #129): 최근 7일 숫자·기기 숫자·피드백(#165)·일별 발송 결과, 탭별 기록 표 (받은 기기·누름률 #148, 30일 보관), 기록 상세
 * 공지사항은 공지 화면에서 봄
 */
@Controller
@RequiredArgsConstructor
public class AdminAlertHistoryController {

    private static final String ALERTS_PATH = "/admin/alerts";
    private static final String ALERTS_VIEW = "admin/alerts";
    private static final String ALERT_DETAIL_VIEW = "admin/alert-detail";

    private final AdminNotificationService adminNotificationService;

    @GetMapping(ALERTS_PATH)
    public String showAlerts(@RequestParam(required = false) String scope,
                             @RequestParam(defaultValue = "1") int page, Model model) {
        AdminNotificationScope selectedScope = AdminNotificationScope.fromParameter(scope);
        Page<?> alertPage = adminNotificationService.findPage(selectedScope, page);
        model.addAttribute("scopes", Arrays.asList(AdminNotificationScope.values()));
        model.addAttribute("selectedScope", selectedScope);
        model.addAttribute("alertRows", alertPage.getContent());
        model.addAttribute("pagination", AdminPagination.of(alertPage));
        model.addAttribute("paginationBasePath", UriComponentsBuilder.fromPath(ALERTS_PATH)
                .queryParam("scope", selectedScope.toParameter()).toUriString());
        model.addAttribute("recordStats", adminNotificationService.countRecentRecords());
        model.addAttribute("deviceStats", adminNotificationService.countDevices());
        model.addAttribute("feedbackCountRows", adminNotificationService.countRecentFeedbacks());
        model.addAttribute("deliveryCountRows", adminNotificationService.summarizeDeliveryCounts());
        return ALERTS_VIEW;
    }

    // 없는 기록·공지: 목록으로 돌아가 안내
    @GetMapping(ALERTS_PATH + "/{notificationId:\\d+}")
    public String showAlertDetail(@PathVariable long notificationId, Model model, RedirectAttributes redirectAttributes) {
        try {
            model.addAttribute("detail", adminNotificationService.findDetail(notificationId));
            return ALERT_DETAIL_VIEW;
        } catch (CustomException exception) {
            AdminFlash.addError(redirectAttributes, exception.getErrorCode());
            return "redirect:" + ALERTS_PATH;
        }
    }
}
