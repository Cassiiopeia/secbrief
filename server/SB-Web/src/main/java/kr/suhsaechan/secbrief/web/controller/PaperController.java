package kr.suhsaechan.secbrief.web.controller;

import java.time.LocalDate;
import kr.suhsaechan.secbrief.advisory.paper.PaperQueryService;
import kr.suhsaechan.secbrief.advisory.paper.dto.PaperDetailResponse;
import kr.suhsaechan.secbrief.advisory.paper.dto.PaperPageResponse;
import kr.suhsaechan.secbrief.advisory.paper.dto.PaperTopicsResponse;
import kr.suhsaechan.secbrief.advisory.paper.dto.PaperTrendResponse;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 보안 논문 API (인증 없음, #193): 연구 분야, 목록(분야·출처·커서), 상세, 주간 트렌드
 * 초록 원문은 어느 응답에도 없음 (AI 요약 + 공식 출판처 링크만)
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/papers")
public class PaperController {

    private final PaperQueryService paperQueryService;

    @GetMapping("/topics")
    public ApiResponse<PaperTopicsResponse> getTopics() {
        return ApiResponse.of(paperQueryService.findTopics());
    }

    @GetMapping
    public ApiResponse<PaperPageResponse> getPapers(@RequestParam(required = false) String topicCode,
                                                    @RequestParam(required = false) String sourceCode,
                                                    @RequestParam(required = false) String cursor,
                                                    @RequestParam(required = false) Integer size) {
        return ApiResponse.of(paperQueryService.findPapers(topicCode, sourceCode, cursor, size));
    }

    @GetMapping("/trends")
    public ApiResponse<PaperTrendResponse> getTrend(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStartDate) {
        return ApiResponse.of(paperQueryService.findTrend(weekStartDate));
    }

    @GetMapping("/{paperId}")
    public ApiResponse<PaperDetailResponse> getPaper(@PathVariable long paperId) {
        return ApiResponse.of(paperQueryService.findPaper(paperId));
    }
}
