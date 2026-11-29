package kr.suhsaechan.secbrief.web.share;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import javax.imageio.ImageIO;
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
import org.springframework.test.web.servlet.MvcResult;

/**
 * 링크 미리보기 그림 /a/{id}/og.png (#126): 인증 없이 PNG 1200x630, 캐시 1시간 + ETag(같으면 304), 없는·잘못된 id 기본 그림 404, 기본 그림 경로
 */
@WebMvcTest(ShareOgImageController.class)
@Import({WebSecurityTestConfig.class, SharedArticleLookup.class, ShareOgImageProvider.class, ShareOgImageRenderer.class,
        ShareImageFonts.class, SharePageBrandColors.class})
class ShareOgImageControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private ArticleSharePreviewQueryService articleSharePreviewQueryService;

    @Test
    void rendersArticleImageWithCacheHeadersAndEntityTag() throws Exception {
        givenArticle();

        MvcResult imageResponse = mockMvc.perform(get("/a/1/og.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=3600, public"))
                .andExpect(header().exists(HttpHeaders.ETAG))
                .andReturn();

        assertOgImageSize(imageResponse.getResponse().getContentAsByteArray());
    }

    @Test
    void returnsNotModifiedWhenEntityTagMatches() throws Exception {
        givenArticle();
        String entityTag = mockMvc.perform(get("/a/1/og.png")).andReturn().getResponse().getHeader(HttpHeaders.ETAG);

        mockMvc.perform(get("/a/1/og.png").header(HttpHeaders.IF_NONE_MATCH, entityTag))
                .andExpect(status().isNotModified());
    }

    @Test
    void returnsDefaultImageWithNotFoundForUnknownArticle() throws Exception {
        given(articleSharePreviewQueryService.findSharePreview(404L)).willReturn(Optional.empty());

        MvcResult imageResponse = mockMvc.perform(get("/a/404/og.png"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=60, public"))
                .andReturn();

        assertOgImageSize(imageResponse.getResponse().getContentAsByteArray());
    }

    @Test
    void returnsDefaultImageWithNotFoundForNonNumericId() throws Exception {
        mockMvc.perform(get("/a/abc/og.png"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));
    }

    @Test
    void servesDefaultImagePath() throws Exception {
        MvcResult imageResponse = mockMvc.perform(get("/share/og-default.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=86400, public"))
                .andReturn();

        assertOgImageSize(imageResponse.getResponse().getContentAsByteArray());
    }

    private void givenArticle() {
        given(articleSharePreviewQueryService.findSharePreview(1L)).willReturn(Optional.of(new ArticleSharePreview(1L,
                "예시 VPN 인증 우회 취약점", "예시 VPN 에서 인증 없이 관리자 화면에 들어갈 수 있어요.", "Example News",
                Instant.parse("2026-11-22T16:30:00Z"), "원격 접속", new BigDecimal("9.8"), true)));
    }

    private static void assertOgImageSize(byte[] pngBytes) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(pngBytes));
        assertThat(image.getWidth()).isEqualTo(ShareOgImageRenderer.IMAGE_WIDTH_PIXELS);
        assertThat(image.getHeight()).isEqualTo(ShareOgImageRenderer.IMAGE_HEIGHT_PIXELS);
    }
}
