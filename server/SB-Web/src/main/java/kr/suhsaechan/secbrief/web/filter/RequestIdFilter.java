package kr.suhsaechan.secbrief.web.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import kr.suhsaechan.secbrief.common.logging.LogMdcKeys;
import kr.suhsaechan.secbrief.common.logging.RequestIdFormat;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 요청 id (모든 경로, 가장 먼저): X-Request-Id(앱이 만든 값) 또는 새 값 > MDC requestId(로그 줄·파일 JSON) > 응답 헤더 (#149, #150)
 * 접근 로그는 실패(4xx·5xx)·느린 요청(3초 이상)만 한 줄. 형식은 RequestIdFormat, MDC 키는 LogMdcKeys
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    // 느린 요청 기준 (3초)
    private static final long SLOW_REQUEST_MILLISECONDS = 3_000;
    private static final int CLIENT_ERROR_STATUS = 400;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String requestId = toRequestId(request.getHeader(RequestIdFormat.REQUEST_ID_HEADER));
        long startedAtNanos = System.nanoTime();
        MDC.put(LogMdcKeys.REQUEST_ID, requestId);
        response.setHeader(RequestIdFormat.REQUEST_ID_HEADER, requestId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            // 실패·느린 요청 한 줄 > MDC 정리 (성공·실패 공통)
            long durationMilliseconds = (System.nanoTime() - startedAtNanos) / 1_000_000;
            int status = response.getStatus();
            if (status >= CLIENT_ERROR_STATUS || durationMilliseconds >= SLOW_REQUEST_MILLISECONDS) {
                log.info("[http] {} {} {} : {}ms", status, request.getMethod(), RequestPaths.withinApplication(request),
                        durationMilliseconds);
            }
            MDC.remove(LogMdcKeys.REQUEST_ID);
        }
    }

    // 알맞은 모양이면 그대로, 아니면 새 UUID
    static String toRequestId(String headerValue) {
        return RequestIdFormat.isAcceptedRequestId(headerValue) ? headerValue : UUID.randomUUID().toString();
    }
}
