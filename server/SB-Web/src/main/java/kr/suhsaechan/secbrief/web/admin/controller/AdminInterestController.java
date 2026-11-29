package kr.suhsaechan.secbrief.web.admin.controller;

import kr.suhsaechan.secbrief.application.admin.interest.AdminInterestService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 관심 기술·분류 현황 (#129): 구독 기기 수, 분야 분포·"그 밖" 비율, 분류 근거, 다시 분류 기록 (항목 편집은 분류 태그 화면)
 */
@Controller
@RequiredArgsConstructor
public class AdminInterestController {

    private final AdminInterestService adminInterestService;

    @GetMapping("/admin/interests")
    public String showInterests(Model model) {
        model.addAttribute("overview", adminInterestService.loadOverview());
        return "admin/interests";
    }
}
