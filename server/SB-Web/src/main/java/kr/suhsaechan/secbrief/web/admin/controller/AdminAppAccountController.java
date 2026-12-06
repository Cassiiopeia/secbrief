package kr.suhsaechan.secbrief.web.admin.controller;

import java.security.Principal;
import java.util.Optional;
import kr.suhsaechan.secbrief.application.account.AdminAccountDeletionResult;
import kr.suhsaechan.secbrief.application.admin.account.AdminAppAccountDetail;
import kr.suhsaechan.secbrief.application.admin.account.AdminAppAccountService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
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
 * 앱 계정 (#127): 기능 상태 한 줄(#317)·숫자 카드·일별 가입·로그인·삭제·인증 실패, 계정 번호로만 찾기 > 상세 > 이메일 요청 삭제(사유 필수, 감사 기록)
 * 삭제 후처리(Firebase 사용자 삭제 등) 실패는 목록에서 다시 시도, 최근 가입 계정 목록(번호만 상세로)
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AdminAppAccountController {

    private static final String ACCOUNTS_PATH = "/admin/accounts";
    // Firebase 사용자 삭제가 실패했을 때 목록 화면에 보일 uid (flash 속성)
    static final String REMAINING_FIREBASE_UID_ATTRIBUTE = "remainingFirebaseUid";
    static final String DELETED_ACCOUNT_ID_ATTRIBUTE = "deletedAccountId";
    // 사유 길이 (admin_audit_log.detail 500자 안)
    private static final int MAXIMUM_REASON_LENGTH = 200;

    private final AdminAppAccountService adminAppAccountService;

    @GetMapping(ACCOUNTS_PATH)
    public String showAccounts(Model model) {
        model.addAttribute("summary", adminAppAccountService.loadSummary());
        model.addAttribute("accountUsageRows", adminAppAccountService.loadAccountUsageRows());
        model.addAttribute("cleanupFailures", adminAppAccountService.findCleanupFailures());
        model.addAttribute("isKakaoLoginConfigured", adminAppAccountService.isKakaoLoginConfigured());
        model.addAttribute("isKakaoUnlinkConfigured", adminAppAccountService.isKakaoUnlinkConfigured());
        model.addAttribute("featureStatus", adminAppAccountService.loadFeatureStatus());
        model.addAttribute("recentAccounts", adminAppAccountService.findRecentAccounts());
        return "admin/accounts";
    }

    /** 계정 번호 찾기 폼: 숫자면 상세로, 아니면 목록에 에러 */
    @GetMapping(ACCOUNTS_PATH + "/search")
    public String searchAccount(@RequestParam(defaultValue = "") String accountId, RedirectAttributes redirectAttributes) {
        Optional<Long> parsedAccountId = parseAccountId(accountId);
        if (parsedAccountId.isEmpty()) {
            AdminFlash.addError(redirectAttributes, ErrorCode.INVALID_REQUEST);
            return "redirect:" + ACCOUNTS_PATH;
        }
        return "redirect:" + ACCOUNTS_PATH + "/" + parsedAccountId.get();
    }

    @GetMapping(ACCOUNTS_PATH + "/{accountId:\\d+}")
    public String showAccountDetail(@PathVariable long accountId, Model model, RedirectAttributes redirectAttributes) {
        Optional<AdminAppAccountDetail> detail = adminAppAccountService.findDetail(accountId);
        if (detail.isEmpty()) {
            AdminFlash.addError(redirectAttributes, ErrorCode.ACCOUNT_NOT_FOUND);
            return "redirect:" + ACCOUNTS_PATH;
        }
        model.addAttribute("account", detail.get());
        return "admin/account-detail";
    }

    @PostMapping(ACCOUNTS_PATH + "/{accountId:\\d+}/delete")
    public String deleteAccount(@PathVariable long accountId, @RequestParam(defaultValue = "") String reason,
                                Principal principal, RedirectAttributes redirectAttributes) {
        String strippedReason = reason.strip();
        if (strippedReason.isEmpty() || strippedReason.length() > MAXIMUM_REASON_LENGTH) {
            AdminFlash.addError(redirectAttributes, ErrorCode.INVALID_REQUEST);
            return "redirect:" + ACCOUNTS_PATH + "/" + accountId;
        }
        try {
            AdminAccountDeletionResult result = adminAppAccountService.deleteAccount(accountId, principal.getName(), strippedReason);
            if (!result.isFirebaseUserDeleted()) {
                redirectAttributes.addFlashAttribute(DELETED_ACCOUNT_ID_ATTRIBUTE, accountId);
                redirectAttributes.addFlashAttribute(REMAINING_FIREBASE_UID_ATTRIBUTE, result.firebaseUid());
            }
            AdminFlash.addMessage(redirectAttributes, "계정 " + accountId + "번을 삭제했어요");
        } catch (CustomException exception) {
            log.warn("[admin account] rejected {} : operation=delete, code={}, accountId={}",
                    exception.getErrorCode().getStatus().value(), exception.getErrorCode().name(), accountId);
            AdminFlash.addError(redirectAttributes, exception.getErrorCode());
        }
        return "redirect:" + ACCOUNTS_PATH;
    }

    @PostMapping(ACCOUNTS_PATH + "/cleanup-failures/{failureId:\\d+}/retry")
    public String retryCleanup(@PathVariable long failureId, RedirectAttributes redirectAttributes) {
        try {
            if (adminAppAccountService.retryCleanup(failureId)) {
                AdminFlash.addMessage(redirectAttributes, "정리를 마쳤어요");
            } else {
                AdminFlash.addMessage(redirectAttributes, "아직 정리하지 못했어요. 목록에 남겨 뒀어요");
            }
        } catch (CustomException exception) {
            log.warn("[admin account] rejected {} : operation=retry cleanup, code={}, failureId={}",
                    exception.getErrorCode().getStatus().value(), exception.getErrorCode().name(), failureId);
            AdminFlash.addError(redirectAttributes, exception.getErrorCode());
        }
        return "redirect:" + ACCOUNTS_PATH;
    }

    private static Optional<Long> parseAccountId(String accountId) {
        try {
            long parsed = Long.parseLong(accountId.strip());
            return parsed > 0 ? Optional.of(parsed) : Optional.empty();
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }
}
