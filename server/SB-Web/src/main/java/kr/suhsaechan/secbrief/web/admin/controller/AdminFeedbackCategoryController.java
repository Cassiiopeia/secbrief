package kr.suhsaechan.secbrief.web.admin.controller;

import java.security.Principal;
import kr.suhsaechan.secbrief.application.feedback.FeedbackCategoryForm;
import kr.suhsaechan.secbrief.application.feedback.FeedbackCategoryService;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.member.feedback.FeedbackCategory;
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
 * 제보 종류 관리 (#149): 표 + 추가, 행마다 이름·설명·순서·켜짐·버그 제보 여부 고치기 (앱은 다음 조회부터 반영, 감사 기록)
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AdminFeedbackCategoryController {

    private static final String CATEGORIES_PATH = "/admin/feedback/categories";
    private static final String CATEGORIES_VIEW = "admin/feedback-categories";
    private static final String REDIRECT_TO_CATEGORIES = "redirect:" + CATEGORIES_PATH;

    private final FeedbackCategoryService feedbackCategoryService;
    private final AdminAuditService adminAuditService;

    @GetMapping(CATEGORIES_PATH)
    public String showCategories(Model model) {
        model.addAttribute("categories", feedbackCategoryService.findAllCategories());
        model.addAttribute("maximumNameLength", FeedbackCategoryForm.MAXIMUM_NAME_LENGTH);
        model.addAttribute("maximumDescriptionLength", FeedbackCategoryForm.MAXIMUM_DESCRIPTION_LENGTH);
        return CATEGORIES_VIEW;
    }

    /**
     * 추가 (켜진 상태로): 코드·이름·설명·순서·버그 제보 여부
     */
    @PostMapping(CATEGORIES_PATH)
    public String createCategory(@RequestParam(defaultValue = "") String code, @RequestParam(defaultValue = "") String name,
                                 @RequestParam(defaultValue = "") String description,
                                 @RequestParam(defaultValue = "0") int sortOrder,
                                 @RequestParam(name = "bugReport", defaultValue = "false") boolean isBugReport,
                                 Principal principal, RedirectAttributes redirectAttributes) {
        try {
            FeedbackCategory category = feedbackCategoryService.create(code,
                    new FeedbackCategoryForm(name, description, sortOrder, true, isBugReport));
            adminAuditService.record(principal.getName(), AdminAuditAction.FEEDBACK_CATEGORY_CREATE, category.getCode(),
                    "sortOrder " + sortOrder + ", bugReport " + isBugReport);
            AdminFlash.addMessage(redirectAttributes, "제보 종류 「" + category.getName() + "」을 추가했어요");
        } catch (CustomException exception) {
            logRejected("create", exception);
            AdminFlash.addError(redirectAttributes, exception.getErrorCode());
        }
        return REDIRECT_TO_CATEGORIES;
    }

    @PostMapping(CATEGORIES_PATH + "/{categoryId}")
    public String updateCategory(@PathVariable long categoryId, @RequestParam(defaultValue = "") String name,
                                 @RequestParam(defaultValue = "") String description,
                                 @RequestParam(defaultValue = "0") int sortOrder,
                                 @RequestParam(name = "enabled", defaultValue = "false") boolean isEnabled,
                                 @RequestParam(name = "bugReport", defaultValue = "false") boolean isBugReport,
                                 Principal principal, RedirectAttributes redirectAttributes) {
        try {
            FeedbackCategory category = feedbackCategoryService.update(categoryId,
                    new FeedbackCategoryForm(name, description, sortOrder, isEnabled, isBugReport));
            adminAuditService.record(principal.getName(), AdminAuditAction.FEEDBACK_CATEGORY_UPDATE, category.getCode(),
                    "enabled " + isEnabled + ", sortOrder " + sortOrder + ", bugReport " + isBugReport);
            AdminFlash.addMessage(redirectAttributes, "제보 종류 「" + category.getName() + "」을 저장했어요");
        } catch (CustomException exception) {
            logRejected("update", exception);
            AdminFlash.addError(redirectAttributes, exception.getErrorCode());
        }
        return REDIRECT_TO_CATEGORIES;
    }

    private static void logRejected(String operation, CustomException exception) {
        log.warn("[admin feedback category] rejected {} : operation={}, code={}",
                exception.getErrorCode().getStatus().value(), operation, exception.getErrorCode().name());
    }
}
