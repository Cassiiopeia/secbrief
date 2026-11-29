package kr.suhsaechan.secbrief.web.admin.controller;

import kr.suhsaechan.secbrief.application.admin.sourcechange.AdminSourceChangeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 원문 변경 (#153): 바뀐 기사·다시 요약 대기·다시 쓴 브리핑·철회·추적 상태, 종류별 건수, 실행 기록, 최근 변경 (보기 전용)
 */
@Controller
@RequiredArgsConstructor
public class AdminSourceChangeController {

    public static final String SOURCE_CHANGES_PATH = "/admin/source-changes";
    private static final String SOURCE_CHANGES_VIEW = "admin/source-changes";

    private final AdminSourceChangeService adminSourceChangeService;

    @GetMapping(SOURCE_CHANGES_PATH)
    public String showSourceChanges(Model model) {
        model.addAttribute("overview", adminSourceChangeService.loadOverview());
        return SOURCE_CHANGES_VIEW;
    }
}
