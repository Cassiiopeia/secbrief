package kr.suhsaechan.secbrief.web.admin.controller;

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.review.ReviewActionInput;
import kr.suhsaechan.secbrief.common.review.ReviewProcessOutcome;
import kr.suhsaechan.secbrief.common.review.ReviewQueueService;
import kr.suhsaechan.secbrief.common.review.query.ReviewKindSummary;
import kr.suhsaechan.secbrief.common.review.query.ReviewQueueOverview;
import kr.suhsaechan.secbrief.common.review.query.ReviewQueueQueryService;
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
 * 공통 검토 큐 관리자 (#168): 검토할 일(종류별 대기·추천 + 최근 처리 기록), 종류 1개 공통 목록, 모든 종류의 처리 POST 한 곳
 * 처리 뒤에는 처리한 화면(returnTo, /admin/ 아래만)으로 돌아감, 감사는 ReviewQueueService
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AdminReviewController {

    public static final String REVIEWS_PATH = "/admin/reviews";
    private static final String REVIEWS_VIEW = "admin/reviews";
    private static final String REVIEW_KIND_VIEW = "admin/review-kind";
    // 돌아갈 화면 접두사 (관리자 화면 밖으로 보내지 않음)
    private static final String RETURN_PATH_PREFIX = "/admin/";
    // 처리 폼 값 중 처리기 입력이 아닌 값 2개
    private static final Set<String> NON_INPUT_PARAMETERS = Set.of("returnTo", "_csrf");
    static final int OVERVIEW_ACTION_LOG_LIMIT = 30;
    static final int KIND_PENDING_LIMIT = 100;
    static final int KIND_RESOLVED_LIMIT = 30;

    private final ReviewQueueQueryService reviewQueueQueryService;
    private final ReviewQueueService reviewQueueService;

    @GetMapping(REVIEWS_PATH)
    public String showOverview(Model model) {
        ReviewQueueOverview overview = reviewQueueQueryService.loadOverview();
        model.addAttribute("overview", overview);
        model.addAttribute("actionLogs", reviewQueueQueryService.loadActionLogs(
                overview.kindSummaries().stream().map(ReviewKindSummary::code).toList(), OVERVIEW_ACTION_LOG_LIMIT));
        return REVIEWS_VIEW;
    }

    /** 종류 1개 공통 목록 (전용 화면이 없는 종류, 있어도 열림) */
    @GetMapping(REVIEWS_PATH + "/{kindCode}")
    public String showKind(@PathVariable String kindCode, Model model) {
        ReviewKindSummary kindSummary = reviewQueueQueryService.findKindSummary(kindCode).orElse(null);
        if (kindSummary == null) {
            return "redirect:" + REVIEWS_PATH;
        }
        List<String> kindCodes = List.of(kindSummary.code());
        model.addAttribute("kindSummary", kindSummary);
        model.addAttribute("pendingItems", reviewQueueQueryService.loadPendingItemViews(kindCodes, KIND_PENDING_LIMIT));
        model.addAttribute("resolvedItems", reviewQueueQueryService.loadResolvedItemViews(kindCodes, KIND_RESOLVED_LIMIT));
        model.addAttribute("actionLogs", reviewQueueQueryService.loadActionLogs(kindCodes, KIND_RESOLVED_LIMIT));
        model.addAttribute("returnPath", REVIEWS_PATH + "/" + kindSummary.code());
        return REVIEW_KIND_VIEW;
    }

    /** 처리 1건 (모든 종류): 폼 값 > 처리기 입력, 안내 문구는 처리기 결과 */
    @PostMapping(REVIEWS_PATH + "/items/{itemId}/actions/{actionCode}")
    public String process(@PathVariable long itemId, @PathVariable String actionCode,
                          @RequestParam Map<String, String> parameters,
                          @RequestParam(required = false) String returnTo, Principal principal,
                          RedirectAttributes redirectAttributes) {
        Map<String, String> inputValues = new HashMap<>(parameters);
        NON_INPUT_PARAMETERS.forEach(inputValues::remove);
        try {
            ReviewProcessOutcome outcome = reviewQueueService.process(itemId, actionCode, new ReviewActionInput(inputValues),
                    principal.getName());
            AdminFlash.addMessage(redirectAttributes, outcome.result().message());
        } catch (CustomException exception) {
            log.warn("[admin review] rejected {} : code={}, action={}", exception.getErrorCode().getStatus().value(),
                    exception.getErrorCode().name(), toLogText(actionCode));
            AdminFlash.addError(redirectAttributes, exception.getErrorCode());
        }
        return "redirect:" + toSafeReturnPath(returnTo);
    }

    // 관리자 화면 안 경로만 (외부 주소·줄바꿈 거부 > 검토할 일)
    static String toSafeReturnPath(String returnTo) {
        if (returnTo == null || !returnTo.startsWith(RETURN_PATH_PREFIX) || returnTo.contains("//")
                || returnTo.chars().anyMatch(character -> character < 0x20 || character == '\\')) {
            return REVIEWS_PATH;
        }
        return returnTo;
    }

    // 로그용 동작 code (영문·숫자·- 만, 32자)
    private static String toLogText(String actionCode) {
        String sanitized = actionCode == null ? "" : actionCode.replaceAll("[^A-Za-z0-9-]", "?");
        return sanitized.length() > 32 ? sanitized.substring(0, 32) : sanitized;
    }
}
