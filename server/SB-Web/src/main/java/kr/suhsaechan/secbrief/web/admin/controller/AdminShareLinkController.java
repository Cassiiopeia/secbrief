package kr.suhsaechan.secbrief.web.admin.controller;

import java.util.List;
import kr.suhsaechan.secbrief.application.admin.usage.AdminShareLinkSummary;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountRow;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountService;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageKind;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 공유 링크 (#129): /a/{id} 방문·인앱 브라우저·미리보기 봇·없는 기사, 앱 열기·스토어 버튼 누름 (개인 식별값 없이 일별 건수만)
 */
@Controller
@RequiredArgsConstructor
public class AdminShareLinkController {

    private final AdminUsageCountService adminUsageCountService;

    @GetMapping("/admin/share-links")
    public String showShareLinks(Model model) {
        List<AdminUsageCountRow> shareLinkRows = adminUsageCountService.summarize(ApiUsageKind.SHARE_LINK);
        model.addAttribute("shareLinkRows", shareLinkRows);
        model.addAttribute("shareLinkSummary", AdminShareLinkSummary.from(shareLinkRows));
        return "admin/share-links";
    }
}
