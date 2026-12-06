package kr.suhsaechan.secbrief.web.controller;

import java.util.List;
import kr.suhsaechan.secbrief.application.glossary.SecurityGlossaryService;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
class SecurityGlossaryController {
    private final SecurityGlossaryService glossary;

    @GetMapping("/api/v1/glossary")
    public ApiResponse<List<SecurityGlossaryService.PublishedTerm>> publishedTerms() {
        return ApiResponse.of(glossary.publishedTerms());
    }
}
