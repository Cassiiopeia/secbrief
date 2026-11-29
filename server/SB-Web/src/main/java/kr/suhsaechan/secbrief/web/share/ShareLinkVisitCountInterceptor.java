package kr.suhsaechan.secbrief.web.share;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 공유 페이지(/a/{id}) 방문 집계 (#129, IP·User-Agent 는 저장하지 않음): GET 200 > 봇·방문(인앱이면 인앱도 +1), 404 > 없는 기사 링크
 * 화면 컨트롤러와 따로 두려고 인터셉터로 둠 (ShareLinkStatsConfig 가 /a/* 에 등록)
 */
@RequiredArgsConstructor
public class ShareLinkVisitCountInterceptor implements HandlerInterceptor {

    private final ApiUsageCounter apiUsageCounter;

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                Exception exception) {
        if (!HttpMethod.GET.matches(request.getMethod())) {
            return;
        }
        if (response.getStatus() == HttpStatus.NOT_FOUND.value()) {
            apiUsageCounter.increment(ApiUsageGroup.SHARE_PAGE_NOT_FOUND);
            return;
        }
        if (response.getStatus() != HttpStatus.OK.value()) {
            return;
        }
        countFoundVisit(ShareVisitorCategory.of(request.getHeader(HttpHeaders.USER_AGENT)));
    }

    private void countFoundVisit(ShareVisitorCategory visitorCategory) {
        switch (visitorCategory) {
            case PREVIEW_BOT -> apiUsageCounter.increment(ApiUsageGroup.SHARE_PREVIEW_BOT);
            case IN_APP_BROWSER -> {
                apiUsageCounter.increment(ApiUsageGroup.SHARE_PAGE_VIEW);
                apiUsageCounter.increment(ApiUsageGroup.SHARE_PAGE_IN_APP_BROWSER);
            }
            case BROWSER -> apiUsageCounter.increment(ApiUsageGroup.SHARE_PAGE_VIEW);
        }
    }
}
