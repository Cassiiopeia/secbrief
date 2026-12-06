package kr.suhsaechan.secbrief.web.admin.controller;

import java.security.Principal;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTopic;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTopicContent;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.application.admin.catalog.AdminCatalogTopicService;
import kr.suhsaechan.secbrief.application.admin.classification.AdminClassificationQueryService;
import kr.suhsaechan.secbrief.application.admin.classification.AdminClassificationService;
import kr.suhsaechan.secbrief.application.admin.label.AdminDisplayLabels;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.review.query.ReviewKindSummary;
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
 * 분류 현황 (#144): 탭 3개 (현황 숫자·분포 / 새 분류 후보 / 주제 목록 편집) + 모으기·다시 판단·다시 분류 버튼
 * 후보 처리(승인·합치기·무시)는 공통 검토 큐 처리 주소 (AdminReviewController, #168), 바꾼 내용은 감사 기록
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AdminClassificationController {

    private static final String CLASSIFICATION_PATH = "/admin/classification";
    private static final String CLASSIFICATION_VIEW = "admin/classification";
    // 탭 3개: overview 현황, proposals 후보, topics 주제
    private static final String OVERVIEW_TAB = "overview";
    private static final String PROPOSALS_TAB = "proposals";
    private static final String TOPICS_TAB = "topics";
    private static final List<String> TAB_KEYS = List.of(OVERVIEW_TAB, PROPOSALS_TAB, TOPICS_TAB);
    // 감사 기록 대상 이름 (처리 버튼)
    private static final String ALL_ARTICLES_TARGET = "ALL";

    private final AdminClassificationQueryService adminClassificationQueryService;
    private final AdminClassificationService adminClassificationService;
    private final AdminCatalogTopicService adminCatalogTopicService;
    private final AdminAuditService adminAuditService;

    @GetMapping(CLASSIFICATION_PATH)
    public String showClassification(@RequestParam(defaultValue = OVERVIEW_TAB) String tab,
                                     @RequestParam(required = false) CatalogTagKind kind, Model model) {
        String selectedTab = TAB_KEYS.contains(tab) ? tab : OVERVIEW_TAB;
        CatalogTagKind selectedKind = kind != null && AdminClassificationQueryService.PROPOSAL_KINDS.contains(kind) ? kind : null;
        model.addAttribute("selectedTab", selectedTab);
        model.addAttribute("summary", adminClassificationQueryService.loadSummary());
        switch (selectedTab) {
            case PROPOSALS_TAB -> {
                List<ReviewKindSummary> proposalKindSummaries = adminClassificationQueryService.loadProposalKindSummaries();
                model.addAttribute("selectedKind", selectedKind);
                model.addAttribute("kindTabs", AdminClassificationQueryService.PROPOSAL_KINDS.stream()
                        .map(proposalKind -> new KindTab(proposalKind, AdminDisplayLabels.ofCatalogTagKind(proposalKind)))
                        .toList());
                model.addAttribute("pendingProposals", adminClassificationQueryService.loadPendingProposals(selectedKind));
                model.addAttribute("resolvedProposals", adminClassificationQueryService.loadResolvedProposals());
                // 추천 기준: 종류 데이터 (3종이 같은 값, 없으면 기본 안내 숫자 없이)
                model.addAttribute("highlightArticleCount", proposalKindSummaries.isEmpty() ? null
                        : proposalKindSummaries.get(0).recommendEvidenceCount());
                model.addAttribute("proposalsReturnPath", CLASSIFICATION_PATH + "?tab=" + PROPOSALS_TAB);
            }
            case TOPICS_TAB -> model.addAttribute("catalogTopics", adminCatalogTopicService.findAll());
            default -> {
                model.addAttribute("topicCountRows", adminClassificationQueryService.loadTopicCountRows());
            }
        }
        return CLASSIFICATION_VIEW;
    }

    /** 기존 기사에서 제품 후보 모으기 (같은 요청을 여러 번 해도 결과는 같음) */
    @PostMapping(CLASSIFICATION_PATH + "/proposals/collect")
    public String collectProductProposals(Principal principal, RedirectAttributes redirectAttributes) {
        int checkedCount = adminClassificationService.collectProductProposals();
        recordAudit(principal, AdminAuditAction.CATALOG_PROPOSAL_COLLECT, ALL_ARTICLES_TARGET, "articles=" + checkedCount);
        AdminFlash.addMessage(redirectAttributes, "기사 " + checkedCount + "건에서 제품 후보를 모았어요");
        return redirectTo(PROPOSALS_TAB);
    }

    /** 일반 주제 기사 AI 다시 판단 (최근 30일, 최대 300건) */
    @PostMapping(CLASSIFICATION_PATH + "/general-reanalysis")
    public String requestGeneralTopicReanalysis(Principal principal, RedirectAttributes redirectAttributes) {
        int requestedCount = adminClassificationService.requestGeneralTopicReanalysis();
        recordAudit(principal, AdminAuditAction.ARTICLE_TOPIC_REANALYZE, ALL_ARTICLES_TARGET, "articles=" + requestedCount);
        AdminFlash.addMessage(redirectAttributes, "일반 주제 기사 " + requestedCount + "건을 AI 가 차례로 다시 판단해요");
        return redirectTo(OVERVIEW_TAB);
    }

    /** 번역이 버려진 해외 기사 다시 번역 (최근 30일, 최대 300건) */
    @PostMapping(CLASSIFICATION_PATH + "/missing-translation-reanalysis")
    public String requestMissingTranslationReanalysis(Principal principal, RedirectAttributes redirectAttributes) {
        int requestedCount = adminClassificationService.requestMissingTranslationReanalysis();
        recordAudit(principal, AdminAuditAction.ARTICLE_TRANSLATION_REANALYZE, ALL_ARTICLES_TARGET, "articles=" + requestedCount);
        AdminFlash.addMessage(redirectAttributes, "번역이 없는 해외 기사 " + requestedCount + "건을 AI 가 차례로 다시 번역해요");
        return redirectTo(OVERVIEW_TAB);
    }

    /** 기사 전체 규칙 다시 분류 */
    @PostMapping(CLASSIFICATION_PATH + "/reclassify")
    public String reclassifyAll(Principal principal, RedirectAttributes redirectAttributes) {
        int requestedCount = adminClassificationService.requestReclassificationOfAll();
        recordAudit(principal, AdminAuditAction.CATALOG_RECLASSIFY, ALL_ARTICLES_TARGET, "articles=" + requestedCount);
        AdminFlash.addMessage(redirectAttributes, "기사 " + requestedCount + "건을 차례로 다시 분류해요");
        return redirectTo(OVERVIEW_TAB);
    }

    /** 주제 추가: code 는 처음 한 번만 정함 (기사가 code 로 연결) */
    @PostMapping(CLASSIFICATION_PATH + "/topics")
    public String createTopic(@RequestParam(required = false) String code, TopicForm form, Principal principal,
                              RedirectAttributes redirectAttributes) {
        try {
            CatalogTopic catalogTopic = adminCatalogTopicService.create(code, form.toContent());
            recordAudit(principal, AdminAuditAction.CATALOG_TOPIC_CREATE, catalogTopic.getCode(), "name=" + catalogTopic.getName());
            AdminFlash.addMessage(redirectAttributes, "「" + catalogTopic.getName() + "」 주제를 추가했어요");
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "topic create");
        }
        return redirectTo(TOPICS_TAB);
    }

    @PostMapping(CLASSIFICATION_PATH + "/topics/{catalogTopicId}")
    public String updateTopic(@PathVariable long catalogTopicId, TopicForm form, Principal principal,
                              RedirectAttributes redirectAttributes) {
        try {
            CatalogTopic catalogTopic = adminCatalogTopicService.update(catalogTopicId, form.toContent());
            recordAudit(principal, AdminAuditAction.CATALOG_TOPIC_UPDATE, catalogTopic.getCode(), "name=" + catalogTopic.getName());
            AdminFlash.addMessage(redirectAttributes, "「" + catalogTopic.getName() + "」 주제를 저장했어요");
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "topic update");
        }
        return redirectTo(TOPICS_TAB);
    }

    @PostMapping(CLASSIFICATION_PATH + "/topics/{catalogTopicId}/visibility")
    public String changeTopicVisibility(@PathVariable long catalogTopicId,
                                        @RequestParam(name = "visible", defaultValue = "false") boolean isVisible,
                                        Principal principal, RedirectAttributes redirectAttributes) {
        try {
            CatalogTopic catalogTopic = adminCatalogTopicService.changeVisible(catalogTopicId, isVisible);
            recordAudit(principal, AdminAuditAction.CATALOG_TOPIC_VISIBILITY, catalogTopic.getCode(), "visible=" + isVisible);
            AdminFlash.addMessage(redirectAttributes,
                    "「" + catalogTopic.getName() + "」 주제를 " + (isVisible ? "다시 보여요" : "숨겼어요"));
        } catch (CustomException exception) {
            rejectWith(exception, redirectAttributes, "topic visibility");
        }
        return redirectTo(TOPICS_TAB);
    }

    private void recordAudit(Principal principal, AdminAuditAction action, String target, String detail) {
        adminAuditService.record(principal.getName(), action, target, detail);
        log.info("[admin classification] {} : target={}", action.name().toLowerCase(), target);
    }

    private static void rejectWith(CustomException exception, RedirectAttributes redirectAttributes, String operation) {
        log.warn("[admin classification] rejected {} : code={}, operation={}", exception.getErrorCode().getStatus().value(),
                exception.getErrorCode().name(), operation);
        AdminFlash.addError(redirectAttributes, exception.getErrorCode());
    }

    private static String redirectTo(String tab) {
        return "redirect:" + CLASSIFICATION_PATH + "?tab=" + tab;
    }

    /** 후보 종류 탭 1개: 종류 + 표시 이름 */
    public record KindTab(CatalogTagKind kind, String label) {
    }

    /** 주제 입력: 이름, 짧은 이름, AI 설명, 별칭, 순서 */
    public record TopicForm(String name, String shortName, String aiDescription, String matchTerms, Integer displayOrder) {

        CatalogTopicContent toContent() {
            return new CatalogTopicContent(name, shortName, aiDescription, matchTerms, displayOrder == null ? 0 : displayOrder);
        }
    }
}
