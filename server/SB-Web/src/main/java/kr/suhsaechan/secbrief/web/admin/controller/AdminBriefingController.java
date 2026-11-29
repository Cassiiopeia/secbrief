package kr.suhsaechan.secbrief.web.admin.controller;

import java.security.Principal;
import kr.suhsaechan.secbrief.application.admin.briefing.AdminBriefingService;
import kr.suhsaechan.secbrief.application.admin.sourcechange.AdminSourceChangeService;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.web.admin.support.AdminFlash;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * AI 브리핑 (#129): 상태별 수·고쳐 쓰기 비율·대응 모아보기 연결률·원문 변경 다시 쓰기 대기(#153)·설정·출처별 표·최근 실패, 기사 1건 미리보기, 기사별 다시 요약 (감사 기록)
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AdminBriefingController {

    private static final String BRIEFINGS_PATH = "/admin/briefings";
    private static final String BRIEFINGS_VIEW = "admin/briefings";
    private static final String BRIEFING_PREVIEW_VIEW = "admin/briefing-preview";

    private final AdminBriefingService adminBriefingService;
    private final AdminSourceChangeService adminSourceChangeService;
    private final AdminAuditService adminAuditService;

    @GetMapping(BRIEFINGS_PATH)
    public String showBriefings(Model model) {
        model.addAttribute("overview", adminBriefingService.loadOverview());
        model.addAttribute("sourceChangeRefreshPendingCount", adminSourceChangeService.countRefreshPending());
        return BRIEFINGS_VIEW;
    }

    // 없는 기사: 목록으로 돌아가 안내
    @GetMapping(BRIEFINGS_PATH + "/{articleId:\\d+}")
    public String showBriefingPreview(@PathVariable long articleId, Model model, RedirectAttributes redirectAttributes) {
        try {
            model.addAttribute("preview", adminBriefingService.findPreview(articleId));
            return BRIEFING_PREVIEW_VIEW;
        } catch (CustomException exception) {
            AdminFlash.addError(redirectAttributes, exception.getErrorCode());
            return "redirect:" + BRIEFINGS_PATH;
        }
    }

    /**
     * 다시 요약: 요약 입력 다시 받기 > 대기로 > 감사 기록 > 미리보기로 돌아가 안내 (AI 호출은 다음 요약 틱)
     */
    @PostMapping(BRIEFINGS_PATH + "/{articleId:\\d+}/resummarize")
    public String requestResummary(@PathVariable long articleId, Principal principal,
                                   RedirectAttributes redirectAttributes) {
        try {
            adminBriefingService.requestResummary(articleId);
            adminAuditService.record(principal.getName(), AdminAuditAction.ARTICLE_RESUMMARIZE, String.valueOf(articleId),
                    "requeued");
            log.info("[admin briefing] requeued : articleId={}", articleId);
            AdminFlash.addMessage(redirectAttributes, "요약 대기에 넣었어요. 다음 요약 작업(3분마다)에서 브리핑을 만들어요");
        } catch (CustomException exception) {
            log.warn("[admin briefing] rejected {} : code={}, articleId={}", exception.getErrorCode().getStatus().value(),
                    exception.getErrorCode().name(), articleId);
            AdminFlash.addError(redirectAttributes, exception.getErrorCode());
        }
        return "redirect:" + BRIEFINGS_PATH + "/" + articleId;
    }
}
