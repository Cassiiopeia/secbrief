package kr.suhsaechan.secbrief.web.filter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;
import kr.suhsaechan.secbrief.common.logging.LogMdcKeys;
import kr.suhsaechan.secbrief.common.logging.RequestIdFormat;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * 요청 id 필터: 앱이 보낸 id 를 MDC·응답 헤더에 그대로, 모양이 틀리면 새 id, 요청이 끝나면 MDC 정리
 */
class RequestIdFilterTest {

    private final RequestIdFilter requestIdFilter = new RequestIdFilter();

    @Test
    void keepsValidRequestIdInMdcAndResponseHeader() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/today");
        request.addHeader(RequestIdFormat.REQUEST_ID_HEADER, "a1b2c3d4-e5f6-4789-9abc-def012345678");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> requestIdInChain = new AtomicReference<>();

        requestIdFilter.doFilter(request, response,
                (chainRequest, chainResponse) -> requestIdInChain.set(MDC.get(LogMdcKeys.REQUEST_ID)));

        assertThat(requestIdInChain.get()).isEqualTo("a1b2c3d4-e5f6-4789-9abc-def012345678");
        assertThat(response.getHeader(RequestIdFormat.REQUEST_ID_HEADER)).isEqualTo("a1b2c3d4-e5f6-4789-9abc-def012345678");
        assertThat(MDC.get(LogMdcKeys.REQUEST_ID)).isNull();
    }

    @Test
    void replacesMissingOrOddRequestId() {
        assertThat(RequestIdFilter.toRequestId(null)).hasSize(36);
        // 로그 줄을 흐트러뜨리는 값(줄바꿈·공백·너무 김·너무 짧음)은 버림
        assertThat(RequestIdFilter.toRequestId("abc\n[fake] log")).isNotEqualTo("abc\n[fake] log").hasSize(36);
        assertThat(RequestIdFilter.toRequestId("x".repeat(65))).hasSize(36);
        assertThat(RequestIdFilter.toRequestId("short")).hasSize(36);
    }
}
