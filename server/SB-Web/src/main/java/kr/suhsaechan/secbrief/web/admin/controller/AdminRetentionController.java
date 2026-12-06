package kr.suhsaechan.secbrief.web.admin.controller;

import java.util.List;
import kr.suhsaechan.secbrief.application.admin.follow.AdminFollowService;
import kr.suhsaechan.secbrief.application.admin.loginprompt.AdminLoginPromptService;
import kr.suhsaechan.secbrief.application.admin.retention.AdminRetentionService;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountService;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageKind;
import kr.suhsaechan.secbrief.member.constant.ClientPlatform;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 리텐션 (#127): 숫자 카드 > 주별 코호트(플랫폼 거르기) > 일 활성 기기 60일 > 저장·알약·로그인 안내 건수 > 좋아요 > 알림 누름률 > 로그인 안내 전환 > 관심 있어요(일별·많은 사안·후속 알림) (#317)
 * 식별값 없는 건수만 (기기·계정을 따라가지 않음)
 */
@Controller
@RequiredArgsConstructor
public class AdminRetentionController {

    private final AdminRetentionService adminRetentionService;
    private final AdminUsageCountService adminUsageCountService;
    private final AdminFollowService adminFollowService;
    private final AdminLoginPromptService adminLoginPromptService;

    @GetMapping("/admin/retention")
    public String showRetention(@RequestParam(required = false) String platform, Model model) {
        // 모르는 플랫폼 값은 전체로
        ClientPlatform selectedPlatform = ClientPlatform.fromValue(platform).orElse(null);
        model.addAttribute("selectedPlatform", selectedPlatform);
        model.addAttribute("platformOptions", List.of(ClientPlatform.values()));
        model.addAttribute("summary", adminRetentionService.loadSummary());
        model.addAttribute("cohortRows", adminRetentionService.loadCohortRows(selectedPlatform));
        model.addAttribute("dailyActiveRows", adminRetentionService.loadDailyActiveDevices(selectedPlatform));
        model.addAttribute("retentionUsageRows", adminUsageCountService.summarize(ApiUsageKind.RETENTION));
        model.addAttribute("likedArticleRows", adminRetentionService.loadMostLikedArticles());
        model.addAttribute("dailyLikeRows", adminRetentionService.loadDailyLikes());
        model.addAttribute("notificationOpenRows", adminRetentionService.loadNotificationOpenRows());
        model.addAttribute("loginPromptRows", adminLoginPromptService.loadPromptRows());
        model.addAttribute("dailyFollowRows", adminFollowService.loadDailyFollows());
        model.addAttribute("followedStoryRows", adminFollowService.loadMostFollowedStories());
        model.addAttribute("followedStoryAlertRows", adminFollowService.loadFollowedStoryAlertRows());
        return "admin/retention";
    }
}
