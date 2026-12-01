package kr.suhsaechan.secbrief.web.admin.controller;

import java.security.Principal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.constant.PaperAbstractUse;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus;
import kr.suhsaechan.secbrief.advisory.paper.PaperTopic;
import kr.suhsaechan.secbrief.application.admin.paper.AdminPaperLabels;
import kr.suhsaechan.secbrief.application.admin.paper.AdminPaperRow;
import kr.suhsaechan.secbrief.application.admin.paper.AdminPaperSearch;
import kr.suhsaechan.secbrief.application.admin.paper.AdminPaperService;
import kr.suhsaechan.secbrief.application.admin.paper.AdminPaperSourceService;
import kr.suhsaechan.secbrief.application.admin.paper.AdminPaperTopicService;
import kr.suhsaechan.secbrief.application.admin.paper.AdminPaperTrendService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.web.admin.support.AdminFlash;
import kr.suhsaechan.secbrief.web.admin.support.AdminPagination;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 보안 논문 관리 (#193): 탭 4개 (논문·요약 검토 / 주간 트렌드 / 연구 분야 / 출처) + 논문 상세·다시 요약·숨기기·분야 바꾸기
 * 트렌드·분야 처리는 AdminPaperTrendController, 요약 실패 검토 처리는 공통 검토 화면(/admin/reviews/PAPER_SUMMARY)
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AdminPaperController {

    static final String PAPERS_PATH = "/admin/papers";
    private static final String PAPERS_VIEW = "admin/papers";
    private static final String PAPER_DETAIL_VIEW = "admin/paper-detail";
    // 탭 4개: papers 논문·요약 검토, trends 주간 트렌드, topics 연구 분야, sources 출처
    static final String PAPERS_TAB = "papers";
    static final String TRENDS_TAB = "trends";
    static final String TOPICS_TAB = "topics";
    private static final String SOURCES_TAB = "sources";
    private static final List<String> TAB_KEYS = List.of(PAPERS_TAB, TRENDS_TAB, TOPICS_TAB, SOURCES_TAB);

    private final AdminPaperService adminPaperService;
    private final AdminPaperTrendService adminPaperTrendService;
    private final AdminPaperTopicService adminPaperTopicService;
    private final AdminPaperSourceService adminPaperSourceService;

    /** 목록 화면: 숫자 카드(탭 공통) + 고른 탭 내용만 읽음 */
    @GetMapping(PAPERS_PATH)
    public String showPapers(@RequestParam(defaultValue = PAPERS_TAB) String tab,
                             @RequestParam(required = false) String status, @RequestParam(required = false) String source,
                             @RequestParam(required = false) String topic, @RequestParam(required = false) String visibility,
                             @RequestParam(required = false) String query, @RequestParam(defaultValue = "1") int page,
                             @RequestParam(required = false) String week, Model model) {
        String selectedTab = TAB_KEYS.contains(tab) ? tab : PAPERS_TAB;
        model.addAttribute("selectedTab", selectedTab);
        model.addAttribute("overview", adminPaperService.loadOverview());
        model.addAttribute("abstractBackfillStatus", adminPaperService.loadAbstractBackfillStatus());
        switch (selectedTab) {
            case TRENDS_TAB -> addTrendAttributes(week, model);
            case TOPICS_TAB -> model.addAttribute("topicRows", adminPaperTopicService.findAllTopics());
            case SOURCES_TAB -> {
                model.addAttribute("paperSourceRows", adminPaperSourceService.findPaperSources());
                model.addAttribute("paperAbstractUses", PaperAbstractUse.values());
            }
            default -> addPaperListAttributes(AdminPaperSearch.of(status, source, topic, visibility, query, page), model);
        }
        return PAPERS_VIEW;
    }

    /** 상세: 없는 논문은 목록으로 돌아가 안내 */
    @GetMapping(PAPERS_PATH + "/{paperId:\\d+}")
    public String showPaperDetail(@PathVariable long paperId, Model model, RedirectAttributes redirectAttributes) {
        try {
            model.addAttribute("detail", adminPaperService.findDetail(paperId));
            model.addAttribute("topicRows", adminPaperTopicService.findAllTopics());
            return PAPER_DETAIL_VIEW;
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "detail");
            return "redirect:" + PAPERS_PATH;
        }
    }

    @PostMapping(PAPERS_PATH + "/{paperId:\\d+}/resummary")
    public String requestResummary(@PathVariable long paperId, Principal principal, RedirectAttributes redirectAttributes) {
        try {
            adminPaperService.requestResummary(paperId, principal.getName());
            log.info("[admin paper] resummary requested : paper={}", paperId);
            AdminFlash.addMessage(redirectAttributes, "요약 대기에 넣었어요. 다음 요약 작업이 다시 요약해요");
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "resummary");
        }
        return redirectToDetail(paperId);
    }

    /** 숨기기·다시 보이기 (hidden: 숨기면 true) */
    @PostMapping(PAPERS_PATH + "/{paperId:\\d+}/visibility")
    public String changeVisibility(@PathVariable long paperId,
                                   @RequestParam(name = "hidden", defaultValue = "false") boolean isHidden,
                                   Principal principal, RedirectAttributes redirectAttributes) {
        try {
            Paper paper = adminPaperService.changeVisibility(paperId, isHidden, principal.getName());
            log.info("[admin paper] visibility changed : paper={}, hidden={}", paperId, isHidden);
            AdminFlash.addMessage(redirectAttributes, "「" + paper.getDisplayTitle() + "」 논문을 "
                    + (isHidden ? "숨겼어요" : "다시 보여요"));
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "visibility");
        }
        return redirectToDetail(paperId);
    }

    @PostMapping(PAPERS_PATH + "/{paperId:\\d+}/topic")
    public String changeTopic(@PathVariable long paperId, @RequestParam(required = false) String topicCode,
                              Principal principal, RedirectAttributes redirectAttributes) {
        try {
            PaperTopic topic = adminPaperService.changeTopic(paperId, topicCode, principal.getName());
            log.info("[admin paper] topic changed : paper={}, topic={}", paperId, topic.getCode());
            AdminFlash.addMessage(redirectAttributes, "분야를 「" + topic.getName() + "」(으)로 바꿨어요");
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "topic");
        }
        return redirectToDetail(paperId);
    }

    /** 출처 초록 사용 범위 바꾸기 (약관 확인 뒤, 다음 수집부터) */
    @PostMapping(PAPERS_PATH + "/sources/{sourceId:\\d+}/abstract-use")
    public String changePaperAbstractUse(@PathVariable long sourceId, @RequestParam(required = false) String paperAbstractUse,
                                         Principal principal, RedirectAttributes redirectAttributes) {
        try {
            Source source = adminPaperSourceService.changePaperAbstractUse(sourceId, paperAbstractUse, principal.getName());
            log.info("[admin paper] abstract use changed : source={}, abstractUse={}", source.getCode(),
                    source.toPaperAbstractUse());
            AdminFlash.addMessage(redirectAttributes, "「" + source.getDisplayName() + "」 초록 범위를 「"
                    + source.toPaperAbstractUse().getLabel() + "」(으)로 바꿨어요. 다음 수집부터 적용해요");
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "abstract-use");
        }
        return "redirect:" + PAPERS_PATH + "?tab=" + SOURCES_TAB;
    }

    // 논문 탭: 조건 목록 1쪽 + 조건 선택지(요약 상태·출처·분야)
    private void addPaperListAttributes(AdminPaperSearch search, Model model) {
        Page<AdminPaperRow> paperPage = adminPaperService.findPapers(search);
        model.addAttribute("search", search);
        model.addAttribute("paperRows", paperPage.getContent());
        model.addAttribute("pagination", AdminPagination.of(paperPage));
        model.addAttribute("paginationBasePath", toListPath(search));
        model.addAttribute("summaryStatusLabelByName", toSummaryStatusLabelByName());
        model.addAttribute("paperSourceRows", adminPaperSourceService.findPaperSources());
        model.addAttribute("topicRows", adminPaperTopicService.findAllTopics());
    }

    // 트렌드 탭: 주 목록 + 고른 주(없으면 최신 주)의 분야별 행
    private void addTrendAttributes(String week, Model model) {
        List<LocalDate> weekStartDates = adminPaperTrendService.findWeekStartDates();
        LocalDate requestedWeek = AdminPaperTrendService.parseWeekStartDate(week);
        LocalDate selectedWeek = requestedWeek != null ? requestedWeek : (weekStartDates.isEmpty() ? null : weekStartDates.get(0));
        model.addAttribute("weekStartDates", weekStartDates);
        model.addAttribute("selectedWeek", selectedWeek);
        model.addAttribute("lastCompletedWeek", adminPaperTrendService.findLastCompletedWeekStartDate());
        model.addAttribute("trendRows", selectedWeek == null ? List.of() : adminPaperTrendService.findWeekRows(selectedWeek));
        model.addAttribute("maximumTrendSummaryLength", AdminPaperTrendService.MAXIMUM_TREND_SUMMARY_LENGTH);
    }

    private static Map<String, String> toSummaryStatusLabelByName() {
        Map<String, String> labelByName = new LinkedHashMap<>();
        Arrays.stream(PaperSummaryStatus.values())
                .forEach(status -> labelByName.put(status.name(), AdminPaperLabels.ofSummaryStatus(status)));
        return labelByName;
    }

    // 쪽 이동 주소: 지금 조건 유지 (page 는 조각이 붙임)
    private static String toListPath(AdminPaperSearch search) {
        UriComponentsBuilder listPath = UriComponentsBuilder.fromPath(PAPERS_PATH).queryParam("tab", PAPERS_TAB);
        addIfPresent(listPath, "status", search.summaryStatus() == null ? null : search.summaryStatus().name());
        addIfPresent(listPath, "source", search.sourceCode());
        addIfPresent(listPath, "topic", search.topicCode());
        addIfPresent(listPath, "visibility", search.visibility());
        addIfPresent(listPath, "query", search.titleQuery());
        return listPath.encode().build().toUriString();
    }

    private static void addIfPresent(UriComponentsBuilder listPath, String parameterName, String value) {
        if (value != null) {
            listPath.queryParam(parameterName, value);
        }
    }

    static void rejectWith(CustomException exception, RedirectAttributes redirectAttributes, String operation) {
        log.warn("[admin paper] rejected {} : code={}, operation={}", exception.getErrorCode().getStatus().value(),
                exception.getErrorCode().name(), operation);
        AdminFlash.addError(redirectAttributes, exception.getErrorCode());
    }

    private static String redirectToDetail(long paperId) {
        return "redirect:" + PAPERS_PATH + "/" + paperId;
    }
}
