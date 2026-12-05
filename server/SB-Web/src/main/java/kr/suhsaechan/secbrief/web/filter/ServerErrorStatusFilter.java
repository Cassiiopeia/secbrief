package kr.suhsaechan.secbrief.web.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorCounter;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorKind;
import lombok.RequiredArgsConstructor;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

/**
 * 5xx 응답 세기: (경로 틀, 메서드 + 상태 코드) 건수. 실제 경로·질의는 저장하지 않음
 * 빈 등록은 ServerErrorWatchConfig (@WebMvcTest 조각 테스트에 딸려 오지 않게)
 */
@RequiredArgsConstructor
public class ServerErrorStatusFilter extends OncePerRequestFilter {

    private static final String UNMATCHED_ROUTE = "(경로 없음)";

    private final ServerErrorCounter serverErrorCounter;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        boolean isCompleted = false;
        try {
            filterChain.doFilter(request, response);
            isCompleted = true;
        } finally {
            // 예외가 필터까지 올라오면 컨테이너가 500 으로 응답
            int status = isCompleted ? response.getStatus() : HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
            if (status >= HttpServletResponse.SC_INTERNAL_SERVER_ERROR) {
                Object routePattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
                serverErrorCounter.record(ServerErrorKind.HTTP_5XX,
                        routePattern == null ? UNMATCHED_ROUTE : routePattern.toString(),
                        request.getMethod() + " " + status);
            }
        }
    }
}
