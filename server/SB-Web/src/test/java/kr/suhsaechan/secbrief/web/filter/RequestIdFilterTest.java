package kr.suhsaechan.secbrief.web.filter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;
import kr.suhsaechan.secbrief.common.logging.LogMdcKeys;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * 요청 id 필터: 형식 맞는 헤더 값은 그대로, 없거나 위조 위험 값은 새 id > MDC·응답 헤더, 끝나면 MDC 비움
 */
class RequestIdFilterTest {

    private final RequestIdFilter requestIdFilter = new RequestIdFilter();

    @Test
    void keepsValidHeaderValueInMdcAndResponse() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/articles");
        request.addHeader(RequestIdFilter.REQUEST_ID_HEADER, "app-1234.abc_DEF");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> requestIdInChain = new AtomicReference<>();

        requestIdFilter.doFilter(request, response,
                new MockFilterChain(new jakarta.servlet.http.HttpServlet() {
                }, (servletRequest, servletResponse, chain) -> requestIdInChain.set(MDC.get(LogMdcKeys.REQUEST_ID))));

        assertThat(requestIdInChain.get()).isEqualTo("app-1234.abc_DEF");
        assertThat(response.getHeader(RequestIdFilter.REQUEST_ID_HEADER)).isEqualTo("app-1234.abc_DEF");
        assertThat(MDC.get(LogMdcKeys.REQUEST_ID)).isNull();
    }

    @Test
    void replacesMissingOrUnsafeValuesWithNewId() {
        assertThat(RequestIdFilter.toRequestId(null)).matches("[0-9a-f-]{36}");
        assertThat(RequestIdFilter.toRequestId("bad\nline")).matches("[0-9a-f-]{36}");
        assertThat(RequestIdFilter.toRequestId("x".repeat(65))).matches("[0-9a-f-]{36}");
    }
}
