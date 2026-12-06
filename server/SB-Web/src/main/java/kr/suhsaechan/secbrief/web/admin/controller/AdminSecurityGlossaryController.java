package kr.suhsaechan.secbrief.web.admin.controller;

import kr.suhsaechan.secbrief.application.glossary.SecurityGlossaryService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.web.admin.support.AdminFlash;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
class AdminSecurityGlossaryController {
    private final SecurityGlossaryService glossary;

    @GetMapping(SecurityGlossaryService.ADMIN_PATH)
    public String show(@RequestParam(required = false) Long definitionId, Model model) {
        model.addAttribute("terms", glossary.terms());
        model.addAttribute("publishedTerms", glossary.publishedTerms());
        model.addAttribute("queuePath", AdminReviewController.REVIEWS_PATH + "/" + SecurityGlossaryService.REVIEW_KIND);
        if (definitionId != null) {
            glossary.findDefinition(definitionId).ifPresent(definition -> model.addAttribute("draft", definition));
        }
        return "admin/glossary";
    }

    @PostMapping(SecurityGlossaryService.ADMIN_PATH)
    public String propose(@RequestParam String termCode, @RequestParam String definition, @RequestParam String sourceUrl,
                          @RequestParam(defaultValue = "false") boolean aiDraft, RedirectAttributes redirect) {
        try {
            glossary.propose(termCode, definition, sourceUrl, aiDraft);
            AdminFlash.addMessage(redirect, "풀이를 검토 큐에 보냈어요.");
            return "redirect:" + AdminReviewController.REVIEWS_PATH + "/" + SecurityGlossaryService.REVIEW_KIND;
        } catch (CustomException exception) {
            AdminFlash.addError(redirect, exception.getErrorCode());
            return "redirect:" + SecurityGlossaryService.ADMIN_PATH;
        }
    }
}
