package kr.suhsaechan.secbrief.web.share;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.dto.ArticleSharePreview;
import kr.suhsaechan.secbrief.advisory.service.ArticleSharePreviewQueryService;
import kr.suhsaechan.secbrief.web.support.WebSecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 공유 앱 유도 화면 /a/{id} (#126): 인증 없이 열림, 원문 링크·원문 제목·무슨 일 없음, 맛보기(한 줄 결론)·배지·출처 이름,
 * OG·Twitter(넓은 그림 1200x630, 설명 = 한 줄 결론 + 앱 안내), 기기별 앱 열기 주소·자동 시도, 브랜드 색, 캐시·Vary 헤더, 404 화면 (예시 값)
 */
@WebMvcTest(SharePreviewController.class)
@Import({WebSecurityTestConfig.class, SharePageLinks.class, SharePageBrandColors.class, SharedArticleLookup.class})
class SharePreviewControllerTest {

    private static final Instant PUBLISHED_AT = Instant.parse("2026-11-22T16:30:00Z");
    private static final String ANDROID_KAKAOTALK_USER_AGENT = "Mozilla/5.0 (Linux; Android 14; SM-S918N Build/UP1A.231005.007; wv) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/131.0.6778.135 Mobile Safari/537.36;KAKAOTALK 2610450";
    private static final String IOS_KAKAOTALK_USER_AGENT = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) "
            + "AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 KAKAOTALK 10.9.5";
    private static final String IOS_SAFARI_USER_AGENT = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) "
            + "AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1";
    private static final String DESKTOP_USER_AGENT = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    private static final String ANDROID_INTENT_URL = "intent://articles/1#Intent;scheme=secbrief;package=kr.suhsaechan.secbrief;"
            + "S.browser_fallback_url=https%3A%2F%2Fplay.google.com%2Fstore%2Fapps%2Fdetails%3Fid%3Dkr.suhsaechan.secbrief;end";

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private ArticleSharePreviewQueryService articleSharePreviewQueryService;

    @Test
    void rendersAppFunnelPreviewWithoutOriginalArticleContent() throws Exception {
        givenBriefedArticle();

        mockMvc.perform(get("/a/1").header(HttpHeaders.USER_AGENT, IOS_SAFARI_USER_AGENT))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(header().string("Cache-Control", "max-age=300, public"))
                .andExpect(header().string("Vary", containsString("User-Agent")))
                .andExpect(content().string(containsString("<h1 id=\"article-title\">예시 VPN 인증 우회 취약점</h1>")))
                .andExpect(content().string(containsString("예시 VPN 에서 인증 없이 관리자 화면에 들어갈 수 있어요.")))
                .andExpect(content().string(containsString("<li class=\"badge\">원격 접속</li>")))
                .andExpect(content().string(containsString("CVSS 9.8")))
                .andExpect(content().string(containsString("악용 중")))
                .andExpect(content().string(containsString("출처 <span>Example News</span>")))
                // 게시일은 한국 시간 (UTC 11-22 16:30 > 11-23)
                .andExpect(content().string(containsString("2026년 11월 23일")))
                .andExpect(content().string(containsString("앱에서 할 수 있어요")))
                .andExpect(content().string(containsString("https://cassiiopeia.github.io/secbrief/privacy.html")))
                .andExpect(content().string(containsString("https://cassiiopeia.github.io/secbrief/terms.html")))
                // 원문 링크·원문 제목·무슨 일·원문 보기 버튼 없음
                .andExpect(content().string(not(containsString("example.test"))))
                .andExpect(content().string(not(containsString("Example VPN authentication bypass"))))
                .andExpect(content().string(not(containsString("무슨 일이에요"))))
                .andExpect(content().string(not(containsString("원문 보기"))))
                // 색은 brand/brand-colors.json 에서 (밝은 바탕 + 어두운 바탕)
                .andExpect(content().string(containsString("--sb-background:#F4F4F0;")))
                .andExpect(content().string(containsString("@media (prefers-color-scheme: dark){:root{--sb-accent:")));
    }

    @Test
    void rendersOpenGraphWithGeneratedWideImageAndTeaserDescription() throws Exception {
        givenBriefedArticle();

        mockMvc.perform(get("/a/1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "<meta property=\"og:title\" content=\"예시 VPN 인증 우회 취약점\"/>")))
                .andExpect(content().string(containsString("<meta property=\"og:description\" content=\""
                        + "예시 VPN 에서 인증 없이 관리자 화면에 들어갈 수 있어요. 앱에서 대응 방법과 영향 대상을 확인해요.\"/>")))
                .andExpect(content().string(containsString(
                        "<meta property=\"og:url\" content=\"https://api.secbrief.suhsaechan.kr/a/1\"/>")))
                .andExpect(content().string(containsString(
                        "<meta property=\"og:image\" content=\"https://api.secbrief.suhsaechan.kr/a/1/og.png\"/>")))
                .andExpect(content().string(containsString("<meta property=\"og:image:width\" content=\"1200\"/>")))
                .andExpect(content().string(containsString("<meta property=\"og:image:height\" content=\"630\"/>")))
                .andExpect(content().string(containsString("<meta name=\"twitter:card\" content=\"summary_large_image\"/>")))
                .andExpect(content().string(containsString("app-id=6837211510, app-argument=https://api.secbrief.suhsaechan.kr/a/1")));
    }

    @Test
    void usesAppValueLineAsDescriptionWhenBriefingIsMissing() throws Exception {
        given(articleSharePreviewQueryService.findSharePreview(2L)).willReturn(Optional.of(new ArticleSharePreview(2L,
                "예시 라우터 원격 실행 취약점", null, "Example News", PUBLISHED_AT, null, null, false)));

        mockMvc.perform(get("/a/2"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("class=\"teaser\""))))
                .andExpect(content().string(not(containsString("class=\"badges\""))))
                .andExpect(content().string(containsString(
                        "<meta property=\"og:description\" content=\"앱에서 대응 방법과 영향 대상을 확인해요.\"/>")));
    }

    @Test
    void androidInAppBrowserGetsIntentUrlAndAutoOpen() throws Exception {
        givenBriefedArticle();

        mockMvc.perform(get("/a/1").header(HttpHeaders.USER_AGENT, ANDROID_KAKAOTALK_USER_AGENT))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"open-in-app\" href=\"" + ANDROID_INTENT_URL + "\"")))
                .andExpect(content().string(containsString("var appOpenUrl = \"" + ANDROID_INTENT_URL.replace("/", "\\/") + "\";")))
                .andExpect(content().string(containsString("var isAutoOpenEnabled = true;")))
                // 버튼 누름 기록: 앱에서 열기 OPEN_APP, 스토어 STORE (#129 받는 쪽)
                .andExpect(content().string(containsString("<a data-share-event=\"OPEN_APP\" class=\"button button-primary\" id=\"open-in-app\"")))
                .andExpect(content().string(containsString("<a data-share-event=\"STORE\" class=\"button button-store\"")))
                .andExpect(content().string(containsString("var shareEventPath = \"\\/api\\/v1\\/share-events\";")))
                // 내 기기 스토어 = Google Play
                .andExpect(content().string(containsString("button button-store store-own\" href=\"https://play.google.com/store/apps/details?id=kr.suhsaechan.secbrief\"")));
    }

    @Test
    void iosInAppBrowserGetsSchemeUrlAndAutoOpen() throws Exception {
        givenBriefedArticle();

        mockMvc.perform(get("/a/1").header(HttpHeaders.USER_AGENT, IOS_KAKAOTALK_USER_AGENT))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"open-in-app\" href=\"secbrief://articles/1\"")))
                .andExpect(content().string(containsString("var appOpenUrl = \"secbrief:\\/\\/articles\\/1\";")))
                .andExpect(content().string(containsString("var isAutoOpenEnabled = true;")))
                .andExpect(content().string(containsString("button button-store store-own\" href=\"https://apps.apple.com/kr/app/id6837211510\"")))
                // 스토어로 자동 이동하는 코드 없음 (스토어 주소는 버튼에만)
                .andExpect(content().string(not(containsString("location.href = 'https://apps.apple.com"))));
    }

    @Test
    void iosSafariDoesNotAutoOpenScheme() throws Exception {
        givenBriefedArticle();

        mockMvc.perform(get("/a/1").header(HttpHeaders.USER_AGENT, IOS_SAFARI_USER_AGENT))
                .andExpect(content().string(containsString("var isAutoOpenEnabled = false;")))
                .andExpect(content().string(containsString("href=\"secbrief://articles/1\"")));
    }

    @Test
    void desktopShowsStoresWithoutOpenButtonOrAutoOpen() throws Exception {
        givenBriefedArticle();

        mockMvc.perform(get("/a/1").header(HttpHeaders.USER_AGENT, DESKTOP_USER_AGENT))
                .andExpect(content().string(not(containsString("id=\"open-in-app\""))))
                .andExpect(content().string(containsString("var isAutoOpenEnabled = false;")))
                .andExpect(content().string(containsString("휴대폰에서 이 링크를 열면 앱에서 바로 볼 수 있어요.")))
                .andExpect(content().string(allOf(containsString("App Store"), containsString("Google Play"))));
    }

    @Test
    void rendersNotFoundPageForUnknownArticle() throws Exception {
        given(articleSharePreviewQueryService.findSharePreview(404L)).willReturn(Optional.empty());

        mockMvc.perform(get("/a/404").header(HttpHeaders.USER_AGENT, IOS_KAKAOTALK_USER_AGENT))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(header().string("Cache-Control", "max-age=60, public"))
                .andExpect(content().string(containsString("소식을 찾지 못했어요")))
                .andExpect(content().string(containsString("RESOURCE_NOT_FOUND")))
                .andExpect(content().string(containsString("href=\"secbrief://\"")))
                .andExpect(content().string(containsString("var isAutoOpenEnabled = false;")))
                .andExpect(content().string(containsString(
                        "<meta property=\"og:image\" content=\"https://api.secbrief.suhsaechan.kr/share/og-default.png\"/>")))
                .andExpect(content().string(containsString("--sb-background:")));
    }

    @Test
    void rendersNotFoundPageForNonNumericIdWithoutQuery() throws Exception {
        mockMvc.perform(get("/a/abc"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("소식을 찾지 못했어요")));
        verify(articleSharePreviewQueryService, never()).findSharePreview(anyLong());
    }

    private void givenBriefedArticle() {
        given(articleSharePreviewQueryService.findSharePreview(1L)).willReturn(Optional.of(new ArticleSharePreview(1L,
                "예시 VPN 인증 우회 취약점", "예시 VPN 에서 인증 없이 관리자 화면에 들어갈 수 있어요.", "Example News", PUBLISHED_AT,
                "원격 접속", new BigDecimal("9.8"), true)));
    }
}
