package kr.suhsaechan.secbrief.web.admin.controller;

import java.security.Principal;
import java.util.List;
import kr.suhsaechan.secbrief.application.admin.briefing.quality.AdminBriefingQualityService;
import kr.suhsaechan.secbrief.application.review.brief.BriefQualityReviewTarget;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.review.query.ReviewQueueQueryService;
import kr.suhsaechan.secbrief.web.admin.support.AdminFlash;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 브리핑 품질 (#164): 숫자(점검·의심·숨김·아직 점검 안 함), 일괄 점검(하루 상한), 의심 브리핑 검토 큐(공통 조각), 출처별 주별 의심률, 사유별 수
 * 큐 처리 POST 는 공통 검토 큐 주소 (AdminReviewController), 처리 뒤 이 화면으로 돌아옴
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AdminBriefingQualityController {

    private static final String QUALITY_PATH = "/admin/briefings/quality";
    static final int PENDING_LIMIT = 50;
    static final int RESOLVED_LIMIT = 20;

    private final AdminBriefingQualityService adminBriefingQualityService;
    private final ReviewQueueQueryService reviewQueueQueryService;
    private final AdminAuditService adminAuditService;

    @GetMapping(QUALITY_PATH)
    public String showQuality(Model model) {
        List<String> kindCodes = List.of(BriefQualityReviewTarget.KIND_CODE);
        model.addAttribute("overview", adminBriefingQualityService.loadOverview());
        model.addAttribute("kindSummary", reviewQueueQueryService.findKindSummary(BriefQualityReviewTarget.KIND_CODE).orElse(null));
        model.addAttribute("pendingItems", reviewQueueQueryService.loadPendingItemViews(kindCodes, PENDING_LIMIT));
        model.addAttribute("resolvedItems", reviewQueueQueryService.loadResolvedItemViews(kindCodes, RESOLVED_LIMIT));
        model.addAttribute("returnPath", QUALITY_PATH);
        return "admin/briefing-quality";
    }

    /** 일괄 점검 시작 (백그라운드, 바로 돌아옴): 시작했으면 감사 기록 */
    @PostMapping(QUALITY_PATH + "/batch")
    public String startBatch(Principal principal, RedirectAttributes redirectAttributes) {
        if (adminBriefingQualityService.isBatchRunning()) {
            AdminFlash.addMessage(redirectAttributes, "이미 일괄 점검을 하고 있어요. 잠시 뒤 새로 고쳐 보세요");
            return "redirect:" + QUALITY_PATH;
        }
        int targetCount = adminBriefingQualityService.startBatch();
        if (targetCount == 0) {
            AdminFlash.addMessage(redirectAttributes, "지금 점검할 브리핑이 없거나 오늘 상한을 다 썼어요");
            return "redirect:" + QUALITY_PATH;
        }
        adminAuditService.record(principal.getName(), AdminAuditAction.BRIEF_QUALITY_BATCH_CHECK, "ALL", "articles=" + targetCount);
        log.info("[admin brief quality] batch started : articles={}", targetCount);
        AdminFlash.addMessage(redirectAttributes, "브리핑 " + targetCount + "건을 원문과 대조하기 시작했어요. 1건에 2~6초 걸려요");
        return "redirect:" + QUALITY_PATH;
    }
}
