package kr.suhsaechan.secbrief.web.share;

import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.dto.ArticleSharePreview;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * 공유 링크 앱 유도 화면 (인증 없음): /a/{articleId} > 기사 맛보기 + 앱 열기·설치, 없는·잘못된 id 는 같은 모양의 404 화면
 * 앱이 있으면 유니버설 링크·앱 링크로 앱이 먼저 열림. 이 화면은 앱이 없을 때·앱 안 브라우저·링크 미리보기(OG)용 (#126)
 * 방문 기기(User-Agent)에 따라 앱 열기 주소·자동 시도가 달라 Vary: User-Agent
 */
@Controller
@RequiredArgsConstructor
public class SharePreviewController {

    static final String ARTICLE_PREVIEW_VIEW = "share/article-preview";
    static final String ARTICLE_NOT_FOUND_VIEW = "share/article-not-found";
    // 요약이 늦게 붙을 수 있어 짧게 (5분), 없는 기사는 곧 생길 수 있어 더 짧게 (1분)
    private static final CacheControl ARTICLE_PREVIEW_CACHE = CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic();
    private static final CacheControl ARTICLE_NOT_FOUND_CACHE = CacheControl.maxAge(Duration.ofMinutes(1)).cachePublic();

    private final SharedArticleLookup sharedArticleLookup;
    private final SharePageLinks sharePageLinks;
    private final SharePageBrandColors sharePageBrandColors;

    @GetMapping(SharePaths.ARTICLE_PREVIEW)
    public String showArticlePreview(@PathVariable String articleId,
                                     @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent,
                                     Model model, HttpServletResponse response) {
        ShareVisitor visitor = ShareVisitor.fromUserAgent(userAgent);
        model.addAttribute("brandCssVariables", sharePageBrandColors.getCssVariables());
        model.addAttribute("links", sharePageLinks);
        model.addAttribute("visitor", visitor);
        model.addAttribute("shareEventPath", SharePaths.SHARE_EVENTS);
        // 404 는 자동 시도 안 함 (열 기사가 없음, 버튼으로만 앱 첫 화면)
        model.addAttribute("isAutoOpenEnabled", false);
        response.setHeader(HttpHeaders.VARY, HttpHeaders.USER_AGENT);
        Optional<ArticleSharePreview> sharePreview = sharedArticleLookup.findSharePreview(articleId);
        if (sharePreview.isEmpty()) {
            model.addAttribute("appOpenUrl", visitor.toAppOpenUrl(sharePageLinks.getAppHomeUrl(), sharePageLinks.getAndroidHomeIntentUrl()));
            response.setStatus(HttpStatus.NOT_FOUND.value());
            response.setHeader(HttpHeaders.CACHE_CONTROL, ARTICLE_NOT_FOUND_CACHE.getHeaderValue());
            return ARTICLE_NOT_FOUND_VIEW;
        }
        ArticleSharePageView page = ArticleSharePageView.of(sharePreview.get(), sharePageLinks, visitor);
        model.addAttribute("page", page);
        model.addAttribute("appOpenUrl", page.appOpenUrl());
        model.addAttribute("isAutoOpenEnabled", visitor.shouldTryAutoOpen());
        response.setHeader(HttpHeaders.CACHE_CONTROL, ARTICLE_PREVIEW_CACHE.getHeaderValue());
        return ARTICLE_PREVIEW_VIEW;
    }
}
