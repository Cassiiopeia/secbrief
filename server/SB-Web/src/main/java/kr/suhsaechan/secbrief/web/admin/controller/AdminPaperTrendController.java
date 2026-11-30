package kr.suhsaechan.secbrief.web.admin.controller;

import java.security.Principal;
import java.time.LocalDate;
import kr.suhsaechan.secbrief.advisory.paper.PaperTopic;
import kr.suhsaechan.secbrief.advisory.paper.PaperTrendWeek;
import kr.suhsaechan.secbrief.application.admin.paper.AdminPaperTopicService;
import kr.suhsaechan.secbrief.application.admin.paper.AdminPaperTrendService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.web.admin.support.AdminFlash;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 보안 논문 주간 트렌드·연구 분야 처리 (#193): 트렌드 다시 만들기·단락 고치기·게시·숨기기, 분야 추가·고치기·보이기
 * 화면은 AdminPaperController 의 trends·topics 탭, 바꾼 내용은 서비스가 감사 기록
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AdminPaperTrendController {

    private static final String TRENDS_PATH = AdminPaperController.PAPERS_PATH + "/trends";
    private static final String TOPICS_PATH = AdminPaperController.PAPERS_PATH + "/topics";

    private final AdminPaperTrendService adminPaperTrendService;
    private final AdminPaperTopicService adminPaperTopicService;

    /** 다시 만들기 (week 없거나 깨지면 끝난 가장 최근 주): AI 단락은 이 요청 안에서 씀 */
    @PostMapping(TRENDS_PATH + "/generate")
    public String generateWeek(@RequestParam(required = false) String week, Principal principal,
                               RedirectAttributes redirectAttributes) {
        LocalDate requestedWeek = AdminPaperTrendService.parseWeekStartDate(week);
        LocalDate weekStartDate = requestedWeek != null ? requestedWeek : adminPaperTrendService.findLastCompletedWeekStartDate();
        int writtenCount = adminPaperTrendService.generateWeek(weekStartDate, principal.getName());
        log.info("[admin paper] trend generated : week={}, written={}", weekStartDate, writtenCount);
        AdminFlash.addMessage(redirectAttributes, weekStartDate + " 주 트렌드를 만들었어요. AI 단락 " + writtenCount + "개를 새로 썼어요");
        return redirectToTrends(weekStartDate);
    }

    @PostMapping(TRENDS_PATH + "/{trendWeekId:\\d+}/summary")
    public String editSummary(@PathVariable long trendWeekId, @RequestParam(required = false) String trendSummary,
                              Principal principal, RedirectAttributes redirectAttributes) {
        try {
            PaperTrendWeek trendWeek = adminPaperTrendService.editSummary(trendWeekId, trendSummary, principal.getName());
            log.info("[admin paper] trend edited : trendWeek={}", trendWeekId);
            AdminFlash.addMessage(redirectAttributes, "트렌드 단락을 저장했어요");
            return redirectToTrends(trendWeek.getWeekStartDate());
        } catch (CustomException exception) {
            AdminPaperController.rejectWith(exception, redirectAttributes, "trend-edit");
            return redirectToTrends(null);
        }
    }

    @PostMapping(TRENDS_PATH + "/{trendWeekId:\\d+}/publish")
    public String publish(@PathVariable long trendWeekId, Principal principal, RedirectAttributes redirectAttributes) {
        try {
            PaperTrendWeek trendWeek = adminPaperTrendService.publish(trendWeekId, principal.getName());
            log.info("[admin paper] trend published : trendWeek={}", trendWeekId);
            AdminFlash.addMessage(redirectAttributes, "트렌드 단락을 게시했어요. 앱에 바로 보여요");
            return redirectToTrends(trendWeek.getWeekStartDate());
        } catch (CustomException exception) {
            AdminPaperController.rejectWith(exception, redirectAttributes, "trend-publish");
            return redirectToTrends(null);
        }
    }

    @PostMapping(TRENDS_PATH + "/{trendWeekId:\\d+}/hide")
    public String hide(@PathVariable long trendWeekId, Principal principal, RedirectAttributes redirectAttributes) {
        try {
            PaperTrendWeek trendWeek = adminPaperTrendService.hide(trendWeekId, principal.getName());
            log.info("[admin paper] trend hidden : trendWeek={}", trendWeekId);
            AdminFlash.addMessage(redirectAttributes, "트렌드 단락을 숨겼어요. 건수는 앱에 그대로 보여요");
            return redirectToTrends(trendWeek.getWeekStartDate());
        } catch (CustomException exception) {
            AdminPaperController.rejectWith(exception, redirectAttributes, "trend-hide");
            return redirectToTrends(null);
        }
    }

    /** 분야 추가: code 는 처음 한 번만 정함 (앱·구독이 code 로 연결) */
    @PostMapping(TOPICS_PATH)
    public String createTopic(@RequestParam(required = false) String code, @RequestParam(required = false) String name,
                              @RequestParam(required = false) String aiDescription,
                              @RequestParam(required = false) Integer displayOrder, Principal principal,
                              RedirectAttributes redirectAttributes) {
        try {
            PaperTopic topic = adminPaperTopicService.create(code, name, aiDescription, displayOrder, principal.getName());
            log.info("[admin paper] topic created : topic={}", topic.getCode());
            AdminFlash.addMessage(redirectAttributes, "「" + topic.getName() + "」 분야를 추가했어요");
        } catch (CustomException exception) {
            AdminPaperController.rejectWith(exception, redirectAttributes, "topic-create");
        }
        return redirectToTopics();
    }

    @PostMapping(TOPICS_PATH + "/{topicId:\\d+}")
    public String updateTopic(@PathVariable long topicId, @RequestParam(required = false) String name,
                              @RequestParam(required = false) String aiDescription,
                              @RequestParam(required = false) Integer displayOrder, Principal principal,
                              RedirectAttributes redirectAttributes) {
        try {
            PaperTopic topic = adminPaperTopicService.update(topicId, name, aiDescription, displayOrder, principal.getName());
            log.info("[admin paper] topic updated : topic={}", topic.getCode());
            AdminFlash.addMessage(redirectAttributes, "「" + topic.getName() + "」 분야를 저장했어요");
        } catch (CustomException exception) {
            AdminPaperController.rejectWith(exception, redirectAttributes, "topic-update");
        }
        return redirectToTopics();
    }

    /** 보이기·숨기기 (visible: 보이면 true) */
    @PostMapping(TOPICS_PATH + "/{topicId:\\d+}/visibility")
    public String changeTopicVisibility(@PathVariable long topicId,
                                        @RequestParam(name = "visible", defaultValue = "false") boolean isVisible,
                                        Principal principal, RedirectAttributes redirectAttributes) {
        try {
            PaperTopic topic = adminPaperTopicService.changeVisible(topicId, isVisible, principal.getName());
            log.info("[admin paper] topic visibility changed : topic={}, visible={}", topic.getCode(), isVisible);
            AdminFlash.addMessage(redirectAttributes, "「" + topic.getName() + "」 분야를 " + (isVisible ? "다시 보여요" : "숨겼어요"));
        } catch (CustomException exception) {
            AdminPaperController.rejectWith(exception, redirectAttributes, "topic-visibility");
        }
        return redirectToTopics();
    }

    private static String redirectToTrends(LocalDate weekStartDate) {
        String trendsTabPath = "redirect:" + AdminPaperController.PAPERS_PATH + "?tab=" + AdminPaperController.TRENDS_TAB;
        return weekStartDate == null ? trendsTabPath : trendsTabPath + "&week=" + weekStartDate;
    }

    private static String redirectToTopics() {
        return "redirect:" + AdminPaperController.PAPERS_PATH + "?tab=" + AdminPaperController.TOPICS_TAB;
    }
}
