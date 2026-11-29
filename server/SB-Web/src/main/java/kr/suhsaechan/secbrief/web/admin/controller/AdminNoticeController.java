package kr.suhsaechan.secbrief.web.admin.controller;

import java.io.IOException;
import java.security.Principal;
import kr.suhsaechan.secbrief.application.notification.notice.AdminNoticeListResult;
import kr.suhsaechan.secbrief.application.notification.notice.AdminNoticeRow;
import kr.suhsaechan.secbrief.application.notification.notice.AdminNoticeService;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeAppRoutePolicy;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeCallToAction;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeForm;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeImageCleanupResult;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeImageService;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeImageUpload;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeModalSchedule;
import kr.suhsaechan.secbrief.application.notification.notice.NoticePublishResult;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.web.admin.support.AdminFlash;
import kr.suhsaechan.secbrief.web.admin.support.AdminPagination;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 공지사항 관리: 표(노출 상태 필터·쪽·모달 집계), 쓰기·고치기(모달·이미지·버튼 + 미리보기), 모달 내리기, 고정, 삭제, 남은 이미지 정리 (감사 기록)
 * 입력이 틀리면 쓴 내용을 그대로 둔 채 같은 화면에 안내 (리다이렉트하지 않음, 고른 이미지 파일만 다시 골라야 함)
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AdminNoticeController {

    private static final String NOTICES_PATH = "/admin/notices";
    private static final String NOTICES_VIEW = "admin/notices";
    private static final String NOTICE_EDIT_VIEW = "admin/notice-edit";
    private static final String REDIRECT_TO_NOTICES = "redirect:" + NOTICES_PATH;
    // 이미지 파일 칸 이름 (notice-form 조각과 같음)
    private static final String IMAGE_PARAMETER = "image";

    private final AdminNoticeService adminNoticeService;
    private final NoticeImageService noticeImageService;
    private final AdminAuditService adminAuditService;

    /**
     * 표: status ALL·INBOX_ONLY·SCHEDULED·SHOWING·ENDED (모르는 값은 ALL), page 1부터
     */
    @GetMapping(NOTICES_PATH)
    public String showNotices(@RequestParam(required = false) String status,
                              @RequestParam(defaultValue = "1") int page, Model model) {
        AdminNoticeListResult listResult = adminNoticeService.findNotices(status, page - 1);
        model.addAttribute("noticeRows", listResult.rows().getContent());
        model.addAttribute("noticePagination", AdminPagination.of(listResult.rows()));
        model.addAttribute("selectedStatusName", listResult.statusName());
        model.addAttribute("countByStatusName", listResult.countByStatusName());
        model.addAttribute("noticeListBasePath", NOTICES_PATH + "?status=" + listResult.statusName());
        model.addAttribute("orphanImageCount", noticeImageService.countOrphanImages());
        return NOTICES_VIEW;
    }

    @GetMapping(NOTICES_PATH + "/new")
    public String showNoticeCreate(Model model) {
        return renderEditor(model, null, NoticeForm.empty(), false, false);
    }

    /**
     * 올리기: (선택) 이미지 저장 > 공지 저장 > (선택) 푸시 > 감사 기록 > 표로 돌아가 결과 안내
     * 체크 상자(isPinned·isModalEnabled·sendPush)는 끄면 값이 오지 않음
     */
    @PostMapping(NOTICES_PATH)
    public String publishNotice(@ModelAttribute NoticeForm noticeForm,
                                @RequestParam(name = IMAGE_PARAMETER, required = false) MultipartFile image,
                                @RequestParam(name = "sendPush", defaultValue = "false") boolean shouldSendPush,
                                Principal principal, Model model, RedirectAttributes redirectAttributes) {
        try {
            NoticePublishResult publishResult = adminNoticeService.publish(noticeForm, toImageUpload(image), shouldSendPush);
            adminAuditService.record(principal.getName(), AdminAuditAction.NOTICE_CREATE,
                    String.valueOf(publishResult.noticeId()), "sendPush " + shouldSendPush + ", sent "
                            + publishResult.sentDeviceCount() + ", held " + publishResult.heldDeviceCount()
                            + ", modal " + noticeForm.isModalEnabled() + ", image " + hasFile(image));
            AdminFlash.addMessage(redirectAttributes, toPublishMessage(publishResult, shouldSendPush));
            return REDIRECT_TO_NOTICES;
        } catch (CustomException exception) {
            logRejected("publish", exception, null);
            model.addAttribute(AdminFlash.ERROR_ATTRIBUTE, AdminFlash.toErrorText(exception.getErrorCode()));
            return renderEditor(model, null, noticeForm, shouldSendPush, hasFile(image));
        }
    }

    @GetMapping(NOTICES_PATH + "/{noticeId}/edit")
    public String showNoticeEdit(@PathVariable long noticeId, Model model, RedirectAttributes redirectAttributes) {
        try {
            return renderEditor(model, adminNoticeService.findNotice(noticeId), null, false, false);
        } catch (CustomException exception) {
            AdminFlash.addError(redirectAttributes, exception.getErrorCode());
            return REDIRECT_TO_NOTICES;
        }
    }

    /**
     * 고치기: (선택) 새 이미지 저장 > 공지 고치기 (이미지 빼기·다시 보여 주기 포함) > 감사 기록
     */
    @PostMapping(NOTICES_PATH + "/{noticeId}")
    public String updateNotice(@PathVariable long noticeId, @ModelAttribute NoticeForm noticeForm,
                               @RequestParam(name = IMAGE_PARAMETER, required = false) MultipartFile image,
                               Principal principal, Model model, RedirectAttributes redirectAttributes) {
        try {
            adminNoticeService.update(noticeId, noticeForm, toImageUpload(image));
            adminAuditService.record(principal.getName(), AdminAuditAction.NOTICE_UPDATE, String.valueOf(noticeId),
                    "pinned " + noticeForm.isPinned() + ", modal " + noticeForm.isModalEnabled() + ", showAgain "
                            + noticeForm.shouldShowAgain() + ", image " + toImageAuditText(image, noticeForm));
            AdminFlash.addMessage(redirectAttributes, noticeForm.shouldShowAgain()
                    ? "공지사항을 고쳤어요. 보지 않기를 누른 사람에게도 다시 보여요"
                    : "공지사항을 고쳤어요");
            return REDIRECT_TO_NOTICES;
        } catch (CustomException exception) {
            logRejected("update", exception, noticeId);
            if (exception.getErrorCode() == ErrorCode.RESOURCE_NOT_FOUND) {
                AdminFlash.addError(redirectAttributes, exception.getErrorCode());
                return REDIRECT_TO_NOTICES;
            }
            model.addAttribute(AdminFlash.ERROR_ATTRIBUTE, AdminFlash.toErrorText(exception.getErrorCode()));
            return renderEditor(model, adminNoticeService.findNotice(noticeId), noticeForm, false, hasFile(image));
        }
    }

    @PostMapping(NOTICES_PATH + "/{noticeId}/pin")
    public String changeNoticePinned(@PathVariable long noticeId,
                                     @RequestParam(name = "pinned", defaultValue = "false") boolean isPinned,
                                     Principal principal, RedirectAttributes redirectAttributes) {
        try {
            adminNoticeService.changePinned(noticeId, isPinned);
            adminAuditService.record(principal.getName(), AdminAuditAction.NOTICE_PIN, String.valueOf(noticeId),
                    "pinned " + isPinned);
            AdminFlash.addMessage(redirectAttributes, isPinned ? "공지사항을 맨 위에 고정했어요" : "고정을 풀었어요");
        } catch (CustomException exception) {
            logRejected("pin", exception, noticeId);
            AdminFlash.addError(redirectAttributes, exception.getErrorCode());
        }
        return REDIRECT_TO_NOTICES;
    }

    /**
     * 모달 내리기 (표의 바로 가기): 모달만 끔, 알림함 글은 그대로
     */
    @PostMapping(NOTICES_PATH + "/{noticeId}/modal-off")
    public String turnOffNoticeModal(@PathVariable long noticeId, Principal principal, RedirectAttributes redirectAttributes) {
        try {
            adminNoticeService.turnOffModal(noticeId);
            adminAuditService.record(principal.getName(), AdminAuditAction.NOTICE_UPDATE, String.valueOf(noticeId),
                    "modal false");
            AdminFlash.addMessage(redirectAttributes, "모달을 내렸어요. 알림함에는 그대로 보여요");
        } catch (CustomException exception) {
            logRejected("modal-off", exception, noticeId);
            AdminFlash.addError(redirectAttributes, exception.getErrorCode());
        }
        return REDIRECT_TO_NOTICES;
    }

    @PostMapping(NOTICES_PATH + "/{noticeId}/delete")
    public String deleteNotice(@PathVariable long noticeId, Principal principal, RedirectAttributes redirectAttributes) {
        try {
            AdminNoticeRow deletedNotice = adminNoticeService.delete(noticeId);
            adminAuditService.record(principal.getName(), AdminAuditAction.NOTICE_DELETE, String.valueOf(noticeId),
                    "title length " + deletedNotice.title().length() + ", image " + deletedNotice.hasImage()
                            + ", shown " + deletedNotice.modalShownCount());
            AdminFlash.addMessage(redirectAttributes, "공지사항을 삭제했어요");
        } catch (CustomException exception) {
            logRejected("delete", exception, noticeId);
            AdminFlash.addError(redirectAttributes, exception.getErrorCode());
        }
        return REDIRECT_TO_NOTICES;
    }

    /**
     * 남은 이미지 정리: 지우지 못한 이미지를 저장소에서 다시 지움 > 결과 안내
     */
    @PostMapping(NOTICES_PATH + "/image-cleanup")
    public String cleanUpOrphanImages(Principal principal, RedirectAttributes redirectAttributes) {
        NoticeImageCleanupResult cleanupResult = noticeImageService.cleanUpOrphanImages();
        adminAuditService.record(principal.getName(), AdminAuditAction.NOTICE_IMAGE_CLEANUP, "orphan",
                "deleted " + cleanupResult.deletedCount() + ", remaining " + cleanupResult.remainingCount());
        if (cleanupResult.remainingCount() > 0) {
            redirectAttributes.addFlashAttribute(AdminFlash.ERROR_ATTRIBUTE, "이미지 " + cleanupResult.remainingCount()
                    + "개를 지우지 못했어요. 저장소 연결을 확인한 뒤 다시 해 주세요. (" + ErrorCode.IMAGE_STORAGE_ERROR.name() + ")");
        } else {
            AdminFlash.addMessage(redirectAttributes, "남은 이미지 " + cleanupResult.deletedCount() + "개를 지웠어요");
        }
        return REDIRECT_TO_NOTICES;
    }

    // 쓰기·고치기 화면: notice 가 null 이면 새 공지, noticeForm 이 null 이면 저장된 값으로 채움
    private String renderEditor(Model model, AdminNoticeRow notice, NoticeForm noticeForm, boolean shouldSendPush,
                                boolean hasPickedImageFile) {
        model.addAttribute("notice", notice);
        model.addAttribute("noticeForm", noticeForm == null ? notice.toForm() : noticeForm);
        model.addAttribute("shouldSendPush", shouldSendPush);
        model.addAttribute("shouldPickImageAgain", hasPickedImageFile);
        model.addAttribute("pushRecipientCount", adminNoticeService.countPushRecipients());
        model.addAttribute("isImageStorageAvailable", noticeImageService.isStorageAvailable());
        model.addAttribute("maximumTitleLength", NoticeForm.MAXIMUM_TITLE_LENGTH);
        model.addAttribute("maximumBodyLength", NoticeForm.MAXIMUM_BODY_LENGTH);
        model.addAttribute("maximumImageAltTextLength", NoticeForm.MAXIMUM_IMAGE_ALT_TEXT_LENGTH);
        model.addAttribute("maximumCallToActionLabelLength", NoticeCallToAction.MAXIMUM_LABEL_LENGTH);
        model.addAttribute("defaultCallToActionLabel", NoticeCallToAction.DEFAULT_LABEL);
        model.addAttribute("maximumImageBytes", NoticeImageService.MAXIMUM_UPLOAD_BYTES);
        model.addAttribute("minimumPriority", NoticeModalSchedule.MINIMUM_PRIORITY);
        model.addAttribute("maximumPriority", NoticeModalSchedule.MAXIMUM_PRIORITY);
        model.addAttribute("appRouteChoices", NoticeAppRoutePolicy.SCREEN_ROUTE_CHOICES);
        return NOTICE_EDIT_VIEW;
    }

    // 고른 파일 > 원본 바이트 (안 골랐으면 null, 읽기 실패는 형식 오류로)
    private static NoticeImageUpload toImageUpload(MultipartFile image) {
        if (!hasFile(image)) {
            return null;
        }
        try {
            return new NoticeImageUpload(image.getBytes());
        } catch (IOException exception) {
            throw new CustomException(ErrorCode.NOTICE_IMAGE_INVALID, "upload read failed");
        }
    }

    private static boolean hasFile(MultipartFile image) {
        return image != null && !image.isEmpty();
    }

    private static String toImageAuditText(MultipartFile image, NoticeForm noticeForm) {
        if (hasFile(image)) {
            return "replaced";
        }
        return noticeForm.shouldRemoveImage() ? "removed" : "kept";
    }

    // 결과 안내: 푸시 안 보냄 / 보낸 기기 수 + 보류 기기 수
    private static String toPublishMessage(NoticePublishResult publishResult, boolean shouldSendPush) {
        if (!shouldSendPush) {
            return "공지사항을 올렸어요";
        }
        if (publishResult.sentDeviceCount() + publishResult.heldDeviceCount() == 0) {
            return "공지사항을 올렸어요 (알림을 받은 기기는 없어요)";
        }
        String message = "공지사항을 올리고 기기 " + publishResult.sentDeviceCount() + "대에 알림을 보냈어요";
        if (publishResult.heldDeviceCount() > 0) {
            message += " (방해 금지 시간인 " + publishResult.heldDeviceCount() + "대는 끝나면 보내요)";
        }
        return message;
    }

    private static void logRejected(String operation, CustomException exception, Long noticeId) {
        log.warn("[admin notice] rejected {} : operation={}, code={}, noticeId={}",
                exception.getErrorCode().getStatus().value(), operation, exception.getErrorCode().name(), noticeId);
    }
}
