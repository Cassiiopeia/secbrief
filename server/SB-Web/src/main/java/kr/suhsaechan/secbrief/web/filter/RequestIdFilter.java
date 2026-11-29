package kr.suhsaechan.secbrief.web.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.common.logging.LogMdcKeys;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 요청 id: X-Request-Id 헤더 값(형식 맞을 때) 또는 새 id > MDC requestId + 응답 헤더 (모든 경로, 가장 먼저)
 * 앱 진단 로그와 서버 로그를 같은 id 로 잇는 용도. 요청이 끝나면 MDC 에서 지움 (성공·실패 공통)
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    // 받는 id 형식: 영문·숫자·. _ - 1~64자 (그 밖은 로그 줄 위조 방지로 버리고 새로 만듦)
    private static final Pattern ACCEPTED_REQUEST_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String requestId = toRequestId(request.getHeader(REQUEST_ID_HEADER));
        MDC.put(LogMdcKeys.REQUEST_ID, requestId);
        response.setHeader(REQUEST_ID_HEADER, requestId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(LogMdcKeys.REQUEST_ID);
        }
    }

    // 헤더 값 > 쓸 id (없거나 형식이 다르면 UUID)
    static String toRequestId(String headerValue) {
        if (headerValue != null && ACCEPTED_REQUEST_ID.matcher(headerValue).matches()) {
            return headerValue;
        }
        return UUID.randomUUID().toString();
    }
}
