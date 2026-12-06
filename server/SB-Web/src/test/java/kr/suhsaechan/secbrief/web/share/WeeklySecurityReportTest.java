package kr.suhsaechan.secbrief.web.share;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import javax.imageio.ImageIO;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.policy.ArticleDraft;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.advisory.service.ArticleSaveService;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WeeklySecurityReportTest extends PostgresContainerTestSupport {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Autowired private MockMvc mvc;
    @Autowired private WeeklySecurityReportQuery query;
    @Autowired private SourceRepository sources;
    @Autowired private ArticleSaveService saves;

    @Test
    void servesOneDatedReportWithOriginalLinksAndCard() throws Exception {
        LocalDate start = query.currentWeekStart();
        Instant monday = start.atStartOfDay(SEOUL).toInstant();
        Source nvd = sources.findByCode(SourceCode.NVD).orElseThrow();
        Source kev = sources.findByCode(SourceCode.CISA_KEV).orElseThrow();

        // 이전 NVD 항목이 이번 주에 KEV 등재되면 CISA 날짜와 링크로 한 번만 보여요.
        save(nvd, "CVE-2099-32001", "등재된 예시 제품", monday.minusSeconds(1), false, false);
        save(kev, "CVE-2099-32001", "등재된 예시 제품", start.atStartOfDay(ZoneOffset.UTC).toInstant(), true, false);
        save(nvd, "CVE-2099-32002", "이번 주 긴급 공지", monday, false, false);
        save(nvd, "CVE-2099-32003", "이전 주 긴급 공지", monday.minusSeconds(1), false, false);
        save(nvd, "CVE-2099-32004", "추정 날짜 공지", monday, false, true);
        save(nvd, "CVE-2099-32005", "다음 주 긴급 공지", monday.plusSeconds(7 * 24 * 60 * 60), false, false);

        String path = "/weekly/" + start;
        mvc.perform(get(SharePaths.WEEKLY_REPORT_API))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.weekStart").value(start.toString()))
                .andExpect(jsonPath("$.data.entries.length()").value(2))
                .andExpect(jsonPath("$.data.entries[0].cveId").value("CVE-2099-32001"))
                .andExpect(jsonPath("$.data.entries[0].kev").value(true))
                .andExpect(jsonPath("$.data.entries[0].sourceUrl").value(containsString("www.cisa.gov")))
                .andExpect(jsonPath("$.data.entries[1].cveId").value("CVE-2099-32002"))
                .andExpect(jsonPath("$.data.entries[1].sourceUrl").value(containsString("example.org")));

        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(content().string(containsString("og:image")))
                .andExpect(content().string(containsString("www.cisa.gov")))
                .andExpect(content().string(containsString("https://example.org/CVE-2099-32002")));

        MvcResult png = mvc.perform(get(path + "/og.png")).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().exists(HttpHeaders.ETAG)).andReturn();
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png.getResponse().getContentAsByteArray()));
        assertThat(image.getWidth()).isEqualTo(1200);
        assertThat(image.getHeight()).isEqualTo(630);
        mvc.perform(get(path + "/og.png").header(HttpHeaders.IF_NONE_MATCH, png.getResponse().getHeader(HttpHeaders.ETAG)))
                .andExpect(status().isNotModified());
        mvc.perform(get("/weekly/" + start.plusDays(1))).andExpect(status().isNotFound());
        mvc.perform(get("/weekly/" + start.plusWeeks(1) + "/og.png")).andExpect(status().isNotFound());
    }

    private void save(Source source, String cve, String title, Instant publishedAt, boolean kev, boolean estimated) {
        ArticleDraft draft = new ArticleDraft(ArticleKind.VULNERABILITY, ArticleRegion.OVERSEAS, title,
                "https://example.org/" + cve + (kev ? "/cisa" : ""), "예시 출처", publishedAt, estimated,
                cve, null, null, kev, true);
        saves.saveOrMerge(source, draft, publishedAt.plusSeconds(1));
    }
}
