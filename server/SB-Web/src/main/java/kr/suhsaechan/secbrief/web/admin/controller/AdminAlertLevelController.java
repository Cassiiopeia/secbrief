package kr.suhsaechan.secbrief.web.admin.controller;

import kr.suhsaechan.secbrief.application.admin.alertlevel.AdminAlertLevelService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 경보 관제판 (#129): 국내 단계 판정(제목 원문 + 읽은 단계), 최근 경보단계 글, 해외 지표 마지막 확인·실패
 */
@Controller
@RequiredArgsConstructor
public class AdminAlertLevelController {

    private final AdminAlertLevelService adminAlertLevelService;

    @GetMapping("/admin/alert-level")
    public String showAlertLevel(Model model) {
        model.addAttribute("overview", adminAlertLevelService.loadOverview());
        return "admin/alert-level";
    }
}
