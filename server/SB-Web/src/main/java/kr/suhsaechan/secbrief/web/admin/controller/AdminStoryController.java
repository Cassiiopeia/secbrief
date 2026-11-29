package kr.suhsaechan.secbrief.web.admin.controller;

import java.security.Principal;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.story.ArticleStory;
import kr.suhsaechan.secbrief.advisory.story.proposal.StoryProposal;
import kr.suhsaechan.secbrief.application.admin.story.AdminStoryQueryService;
import kr.suhsaechan.secbrief.application.admin.story.AdminStoryRow;
import kr.suhsaechan.secbrief.application.admin.story.AdminStoryService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 같은 사건 묶음 (#163): 탭 3개 (현황 숫자·정확도 표본 / 묶음 후보 묶기·무시 / 묶음 나누기·합치기·대표 바꾸기) + 판정 다시 하기
 * 바꾼 내용은 감사 기록
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AdminStoryController {

    private static final String STORIES_PATH = "/admin/stories";
    private static final String STORIES_VIEW = "admin/stories";
    // 탭 3개: overview 현황, proposals 후보, stories 묶음
    private static final String OVERVIEW_TAB = "overview";
    private static final String PROPOSALS_TAB = "proposals";
    private static final String STORIES_TAB = "stories";
    private static final List<String> TAB_KEYS = List.of(OVERVIEW_TAB, PROPOSALS_TAB, STORIES_TAB);
    // 감사 기록 대상 이름 (판정 다시 하기)
    private static final String RECENT_ARTICLES_TARGET = "RECENT";

    private final AdminStoryQueryService adminStoryQueryService;
    private final AdminStoryService adminStoryService;
    private final AdminAuditService adminAuditService;

    @GetMapping(STORIES_PATH)
    public String showStories(@RequestParam(defaultValue = OVERVIEW_TAB) String tab,
                              @RequestParam(defaultValue = "0") int page, Model model) {
        String selectedTab = TAB_KEYS.contains(tab) ? tab : OVERVIEW_TAB;
        model.addAttribute("selectedTab", selectedTab);
        model.addAttribute("summary", adminStoryQueryService.loadSummary());
        switch (selectedTab) {
            case PROPOSALS_TAB -> {
                model.addAttribute("pendingProposals", adminStoryQueryService.loadPendingProposals());
                model.addAttribute("resolvedProposals", adminStoryQueryService.loadResolvedProposals());
            }
            case STORIES_TAB -> {
                int selectedPage = Math.max(0, page);
                List<AdminStoryRow> stories = adminStoryQueryService.loadStories(selectedPage);
                model.addAttribute("stories", stories);
                model.addAttribute("page", selectedPage);
                model.addAttribute("hasNextPage", stories.size() == AdminStoryQueryService.STORY_PAGE_SIZE);
            }
            default -> model.addAttribute("autoSampleStories", adminStoryQueryService.loadRecentAutoStories());
        }
        return STORIES_VIEW;
    }

    @PostMapping(STORIES_PATH + "/proposals/{proposalId}/approve")
    public String approveProposal(@PathVariable long proposalId, Principal principal, RedirectAttributes redirectAttributes) {
        try {
            ArticleStory story = adminStoryService.approveProposal(proposalId);
            recordAudit(principal, AdminAuditAction.STORY_PROPOSAL_APPROVE, String.valueOf(proposalId), "story=" + story.getId());
            AdminFlash.addMessage(redirectAttributes, "두 기사를 묶음 #" + story.getId() + " 에 묶었어요");
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "approve");
        }
        return redirectTo(PROPOSALS_TAB);
    }

    @PostMapping(STORIES_PATH + "/proposals/{proposalId}/ignore")
    public String ignoreProposal(@PathVariable long proposalId, Principal principal, RedirectAttributes redirectAttributes) {
        try {
            StoryProposal proposal = adminStoryService.ignoreProposal(proposalId);
            recordAudit(principal, AdminAuditAction.STORY_PROPOSAL_IGNORE, String.valueOf(proposalId),
                    "articles=" + proposal.getSubjectArticleId() + "," + proposal.getTargetArticleId());
            AdminFlash.addMessage(redirectAttributes, "후보를 무시했어요. 두 기사는 다시 묶지 않아요");
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "ignore");
        }
        return redirectTo(PROPOSALS_TAB);
    }

    /** 기사 1건 나누기 (현황 표본·묶음 탭 공통, 돌아갈 탭은 returnTab) */
    @PostMapping(STORIES_PATH + "/articles/{articleId}/split")
    public String splitArticle(@PathVariable long articleId, @RequestParam(defaultValue = STORIES_TAB) String returnTab,
                               Principal principal, RedirectAttributes redirectAttributes) {
        try {
            Optional<ArticleStory> remainingStory = adminStoryService.splitArticle(articleId);
            recordAudit(principal, AdminAuditAction.STORY_SPLIT, String.valueOf(articleId),
                    "story=" + remainingStory.map(story -> String.valueOf(story.getId())).orElse("deleted"));
            AdminFlash.addMessage(redirectAttributes, remainingStory.isPresent()
                    ? "기사를 묶음에서 뺐어요. 다시 같이 묶지 않아요"
                    : "기사를 빼서 1건만 남은 묶음을 풀었어요");
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "split");
        }
        return redirectTo(TAB_KEYS.contains(returnTab) ? returnTab : STORIES_TAB);
    }

    @PostMapping(STORIES_PATH + "/{storyId}/merge")
    public String mergeStory(@PathVariable long storyId, @RequestParam long targetStoryId, Principal principal,
                             RedirectAttributes redirectAttributes) {
        try {
            ArticleStory story = adminStoryService.mergeStories(storyId, targetStoryId);
            recordAudit(principal, AdminAuditAction.STORY_MERGE, String.valueOf(storyId), "target=" + targetStoryId);
            AdminFlash.addMessage(redirectAttributes, "묶음 #" + storyId + " 을 #" + story.getId() + " 에 합쳤어요");
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "merge");
        }
        return redirectTo(STORIES_TAB);
    }

    @PostMapping(STORIES_PATH + "/{storyId}/lead")
    public String changeLead(@PathVariable long storyId, @RequestParam long articleId, Principal principal,
                             RedirectAttributes redirectAttributes) {
        try {
            adminStoryService.changeLead(storyId, articleId);
            recordAudit(principal, AdminAuditAction.STORY_LEAD_CHANGE, String.valueOf(storyId), "article=" + articleId);
            AdminFlash.addMessage(redirectAttributes, "묶음 #" + storyId + " 대표를 바꿨어요");
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "lead");
        }
        return redirectTo(STORIES_TAB);
    }

    /** 판정 다시 하기 (최근 14일 묶이지 않은 기사) */
    @PostMapping(STORIES_PATH + "/recheck")
    public String requestRecheck(Principal principal, RedirectAttributes redirectAttributes) {
        int requestedCount = adminStoryService.requestRecheck();
        recordAudit(principal, AdminAuditAction.STORY_RECHECK, RECENT_ARTICLES_TARGET, "articles=" + requestedCount);
        AdminFlash.addMessage(redirectAttributes, "기사 " + requestedCount + "건을 다음 묶기 틱부터 다시 판정해요");
        return redirectTo(OVERVIEW_TAB);
    }

    private void recordAudit(Principal principal, AdminAuditAction action, String target, String detail) {
        adminAuditService.record(principal.getName(), action, target, detail);
        log.info("[admin story] {} : target={}", action.name().toLowerCase(), target);
    }

    private static void rejectWith(CustomException exception, RedirectAttributes redirectAttributes, String operation) {
        log.warn("[admin story] rejected {} : code={}, operation={}", exception.getErrorCode().getStatus().value(),
                exception.getErrorCode().name(), operation);
        AdminFlash.addError(redirectAttributes, exception.getErrorCode());
    }

    private static String redirectTo(String tab) {
        return "redirect:" + STORIES_PATH + "?tab=" + tab;
    }
}
