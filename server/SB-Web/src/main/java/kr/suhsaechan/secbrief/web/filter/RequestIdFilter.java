package kr.suhsaechan.secbrief.web.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 요청 id: 들어온 X-Request-Id(앱이 만든 값) 또는 새 값 > 로그 MDC requestId > 응답 헤더 (#149)
 * 제보 진단의 요청 id 로 서버 로그를 바로 찾음. 실패(4xx·5xx)·느린 요청(3초 이상)만 한 줄 남김 (성공 요청은 남기지 않음)
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    // 로그 패턴 logging.pattern.correlation 이 읽는 MDC 키 (application.yml)
    public static final String REQUEST_ID_MDC_KEY = "requestId";
    // 받는 요청 id 모양: 영숫자·- 8~64자 (그 밖은 로그 오염 방지로 버리고 새로 만듦)
    private static final Pattern REQUEST_ID_PATTERN = Pattern.compile("[A-Za-z0-9-]{8,64}");
    // 느린 요청 기준 (3초)
    private static final long SLOW_REQUEST_MILLISECONDS = 3_000;
    private static final int CLIENT_ERROR_STATUS = 400;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String requestId = toRequestId(request.getHeader(REQUEST_ID_HEADER));
        long startedAtNanos = System.nanoTime();
        MDC.put(REQUEST_ID_MDC_KEY, requestId);
        response.setHeader(REQUEST_ID_HEADER, requestId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            // 실패·느린 요청 한 줄 (성공·실패 공통으로 MDC 정리)
            long durationMilliseconds = (System.nanoTime() - startedAtNanos) / 1_000_000;
            int status = response.getStatus();
            if (status >= CLIENT_ERROR_STATUS || durationMilliseconds >= SLOW_REQUEST_MILLISECONDS) {
                log.info("[http] {} {} {} : {}ms", status, request.getMethod(), RequestPaths.withinApplication(request),
                        durationMilliseconds);
            }
            MDC.remove(REQUEST_ID_MDC_KEY);
        }
    }

    // 알맞은 모양이면 그대로, 아니면 새 UUID
    static String toRequestId(String headerValue) {
        return headerValue != null && REQUEST_ID_PATTERN.matcher(headerValue).matches()
                ? headerValue
                : UUID.randomUUID().toString();
    }
}
