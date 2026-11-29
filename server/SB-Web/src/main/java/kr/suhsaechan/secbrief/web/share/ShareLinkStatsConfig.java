package kr.suhsaechan.secbrief.web.share;

import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 공유 페이지 방문 집계 인터셉터 등록 (/a/*, #129)
 */
@Configuration
@RequiredArgsConstructor
public class ShareLinkStatsConfig implements WebMvcConfigurer {

    // 기사 미리보기 1단계 경로만 (/a/{articleId})
    private static final String ARTICLE_PREVIEW_PATTERN = SharePaths.ARTICLE_PREVIEW_PREFIX + "*";

    private final ApiUsageCounter apiUsageCounter;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ShareLinkVisitCountInterceptor(apiUsageCounter)).addPathPatterns(ARTICLE_PREVIEW_PATTERN);
    }
}
