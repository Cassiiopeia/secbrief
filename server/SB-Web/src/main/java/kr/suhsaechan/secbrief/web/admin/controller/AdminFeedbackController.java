package kr.suhsaechan.secbrief.web.admin.controller;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.Arrays;
import kr.suhsaechan.secbrief.application.feedback.FeedbackSubmissionPolicy;
import kr.suhsaechan.secbrief.application.feedback.admin.AdminFeedbackListPage;
import kr.suhsaechan.secbrief.application.feedback.admin.AdminFeedbackSearch;
import kr.suhsaechan.secbrief.application.feedback.admin.AdminFeedbackService;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.feedback.FeedbackStatus;
import kr.suhsaechan.secbrief.web.admin.support.AdminFlash;
import kr.suhsaechan.secbrief.web.admin.support.AdminPagination;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 의견·제보 관리 (#149): 목록(상태 탭·거르기·쪽), 상세(글·사진·진단·비슷한 제보), 상태·메모 바꾸기(감사 기록), 사진·진단 JSON 내려받기
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AdminFeedbackController {

    private static final String FEEDBACK_PATH = "/admin/feedback";
    private static final String FEEDBACK_LIST_VIEW = "admin/feedback";
    private static final String FEEDBACK_DETAIL_VIEW = "admin/feedback-detail";
    private static final String REDIRECT_TO_LIST = "redirect:" + FEEDBACK_PATH;
    // 거르기 칸 이름 6개 (주소 쿼리, 쪽을 넘겨도 유지)
    private static final String STATUS_PARAMETER = "status";
    private static final String CATEGORY_PARAMETER = "category";
    private static final String PLATFORM_PARAMETER = "platform";
    private static final String APP_VERSION_PARAMETER = "appVersion";
    private static final String ERROR_CODE_PARAMETER = "errorCode";
    private static final String REQUEST_ID_PARAMETER = "requestId";
    // 사진은 관리자만 보는 비공개 자료: 브라우저 저장소에 남기지 않음
    private static final CacheControl PRIVATE_NO_STORE = CacheControl.noStore().cachePrivate();

    private final AdminFeedbackService adminFeedbackService;
    private final AdminAuditService adminAuditService;

    @GetMapping(FEEDBACK_PATH)
    public String showFeedbackList(@RequestParam(name = STATUS_PARAMETER, required = false) String statusParameter,
                                   @RequestParam(name = CATEGORY_PARAMETER, required = false) String categoryCode,
                                   @RequestParam(name = PLATFORM_PARAMETER, required = false) String platform,
                                   @RequestParam(name = APP_VERSION_PARAMETER, required = false) String appVersion,
                                   @RequestParam(name = ERROR_CODE_PARAMETER, required = false) String errorCode,
                                   @RequestParam(name = REQUEST_ID_PARAMETER, required = false) String requestId,
                                   @RequestParam(name = "page", defaultValue = "1") String pageParameter, Model model) {
        AdminFeedbackSearch search = new AdminFeedbackSearch(toStatus(statusParameter), categoryCode, platform, appVersion,
                errorCode, requestId, parsePageNumber(pageParameter) - 1);
        AdminFeedbackListPage listPage = adminFeedbackService.search(search);
        model.addAttribute("search", search);
        model.addAttribute("listPage", listPage);
        model.addAttribute("feedbackRows", listPage.rowPage().getContent());
        model.addAttribute("pagination", AdminPagination.of(listPage.rowPage()));
        model.addAttribute("paginationBasePath", toListPath(search, true));
        model.addAttribute("statusTabPathWithoutStatus", toListPath(search, false));
        model.addAttribute("statuses", FeedbackStatus.values());
        return FEEDBACK_LIST_VIEW;
    }

    @GetMapping(FEEDBACK_PATH + "/{feedbackId}")
    public String showFeedbackDetail(@PathVariable long feedbackId, Model model, RedirectAttributes redirectAttributes) {
        try {
            model.addAttribute("detail", adminFeedbackService.findDetail(feedbackId));
            model.addAttribute("statuses", FeedbackStatus.values());
            model.addAttribute("maximumMemoLength", FeedbackSubmissionPolicy.MAXIMUM_MEMO_LENGTH);
            return FEEDBACK_DETAIL_VIEW;
        } catch (CustomException exception) {
            AdminFlash.addError(redirectAttributes, exception.getErrorCode());
            return REDIRECT_TO_LIST;
        }
    }

    /**
     * 상태·메모 바꾸기 > 감사 기록 > 상세로 돌아가 안내
     */
    @PostMapping(FEEDBACK_PATH + "/{feedbackId}/handling")
    public String changeHandling(@PathVariable long feedbackId, @RequestParam(STATUS_PARAMETER) String statusParameter,
                                 @RequestParam(name = "memo", defaultValue = "") String memo, Principal principal,
                                 RedirectAttributes redirectAttributes) {
        FeedbackStatus status = toStatus(statusParameter);
        String detailRedirect = "redirect:" + FEEDBACK_PATH + "/" + feedbackId;
        if (status == null) {
            AdminFlash.addError(redirectAttributes, ErrorCode.INVALID_REQUEST);
            return detailRedirect;
        }
        try {
            FeedbackStatus previousStatus = adminFeedbackService.changeHandling(feedbackId, status, memo);
            adminAuditService.record(principal.getName(), AdminAuditAction.FEEDBACK_HANDLING_CHANGE,
                    String.valueOf(feedbackId), previousStatus.name() + " -> " + status.name() + ", memo length " + memo.strip().length());
            AdminFlash.addMessage(redirectAttributes, "제보를 「" + status.getLabel() + "」 상태로 저장했어요");
        } catch (CustomException exception) {
            log.warn("[admin feedback] rejected {} : operation=handling, code={}, feedbackId={}",
                    exception.getErrorCode().getStatus().value(), exception.getErrorCode().name(), feedbackId);
            AdminFlash.addError(redirectAttributes, exception.getErrorCode());
        }
        return detailRedirect;
    }

    @GetMapping(FEEDBACK_PATH + "/{feedbackId}/images/{imageId}")
    public ResponseEntity<byte[]> showImage(@PathVariable long feedbackId, @PathVariable long imageId) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(PRIVATE_NO_STORE)
                .body(adminFeedbackService.readImage(feedbackId, imageId));
    }

    /**
     * 진단 JSON 내려받기 (파일 이름 secbrief-feedback-{번호}-diagnostics.json)
     */
    @GetMapping(FEEDBACK_PATH + "/{feedbackId}/diagnostics.json")
    public ResponseEntity<byte[]> downloadDiagnostics(@PathVariable long feedbackId) {
        byte[] diagnosticsBytes = adminFeedbackService.findDiagnosticsJson(feedbackId).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .cacheControl(PRIVATE_NO_STORE)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("secbrief-feedback-" + feedbackId + "-diagnostics.json").build().toString())
                .body(diagnosticsBytes);
    }

    // 모르는 상태 값은 전체 (화면은 열림)
    private static FeedbackStatus toStatus(String statusParameter) {
        return Arrays.stream(FeedbackStatus.values())
                .filter(status -> status.name().equals(statusParameter))
                .findFirst()
                .orElse(null);
    }

    // 지금 거르기를 담은 목록 주소 (상태 탭은 상태만 빼고, 쪽 번호는 상태까지)
    private static String toListPath(AdminFeedbackSearch search, boolean isStatusIncluded) {
        UriComponentsBuilder listPath = UriComponentsBuilder.fromPath(FEEDBACK_PATH);
        if (isStatusIncluded && search.status() != null) {
            listPath.queryParam(STATUS_PARAMETER, search.status().name());
        }
        addIfPresent(listPath, CATEGORY_PARAMETER, search.categoryCode());
        addIfPresent(listPath, PLATFORM_PARAMETER, search.platform());
        addIfPresent(listPath, APP_VERSION_PARAMETER, search.appVersion());
        addIfPresent(listPath, ERROR_CODE_PARAMETER, search.errorCode());
        addIfPresent(listPath, REQUEST_ID_PARAMETER, search.requestId());
        return listPath.encode().build().toUriString();
    }

    private static void addIfPresent(UriComponentsBuilder listPath, String parameterName, String value) {
        if (value != null) {
            listPath.queryParam(parameterName, value);
        }
    }

    // 숫자가 아니거나 0 이하면 1쪽
    private static int parsePageNumber(String pageParameter) {
        try {
            return Math.max(1, Integer.parseInt(pageParameter));
        } catch (NumberFormatException exception) {
            return 1;
        }
    }
}
