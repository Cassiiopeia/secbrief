package kr.suhsaechan.secbrief.web.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.suhsaechan.secbrief.advisory.dto.WidgetSummaryResponse;
import kr.suhsaechan.secbrief.advisory.service.WidgetSummaryQueryService;
import kr.suhsaechan.secbrief.web.support.WebSecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 위젯 요약 API: {data} 감싸기, 위젯이 읽는 필드 이름(urgentTodayCount, latestUrgent.id·title), 긴급 없음은 null (#325)
 */
@WebMvcTest(WidgetSummaryController.class)
@Import(WebSecurityTestConfig.class)
class WidgetSummaryControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private WidgetSummaryQueryService widgetSummaryQueryService;

    @Test
    void returnsCountAndLatestUrgentWrappedInData() throws Exception {
        given(widgetSummaryQueryService.findWidgetSummary())
                .willReturn(new WidgetSummaryResponse(3, new WidgetSummaryResponse.LatestUrgent(123L, "원격 코드 실행 취약점")));

        mockMvc.perform(get("/api/v1/widget/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.urgentTodayCount").value(3))
                .andExpect(jsonPath("$.data.latestUrgent.id").value(123))
                .andExpect(jsonPath("$.data.latestUrgent.title").value("원격 코드 실행 취약점"));
    }

    @Test
    void returnsNullLatestUrgentWhenNone() throws Exception {
        given(widgetSummaryQueryService.findWidgetSummary()).willReturn(new WidgetSummaryResponse(0, null));

        mockMvc.perform(get("/api/v1/widget/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.urgentTodayCount").value(0))
                .andExpect(jsonPath("$.data.latestUrgent").value(nullValue()));
    }
}
