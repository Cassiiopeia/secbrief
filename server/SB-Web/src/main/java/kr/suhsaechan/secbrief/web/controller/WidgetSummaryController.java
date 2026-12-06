package kr.suhsaechan.secbrief.web.controller;

import kr.suhsaechan.secbrief.advisory.dto.WidgetSummaryResponse;
import kr.suhsaechan.secbrief.advisory.service.WidgetSummaryQueryService;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 홈 화면 위젯 요약 API (인증 없음): 오늘 긴급 수 + 최근 긴급 1건, 위젯이 직접 부름
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/widget")
public class WidgetSummaryController {

    private final WidgetSummaryQueryService widgetSummaryQueryService;

    @GetMapping("/summary")
    public ApiResponse<WidgetSummaryResponse> getWidgetSummary() {
        return ApiResponse.of(widgetSummaryQueryService.findWidgetSummary());
    }
}
