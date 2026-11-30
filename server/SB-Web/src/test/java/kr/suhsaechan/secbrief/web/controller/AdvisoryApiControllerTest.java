package kr.suhsaechan.secbrief.web.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.constant.ArticleImportance;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.CollectStatus;
import kr.suhsaechan.secbrief.advisory.dto.ArticlePageResponse;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;
import kr.suhsaechan.secbrief.advisory.dto.ArticleSearchCondition;
import kr.suhsaechan.secbrief.advisory.dto.SourceStatusResponse;
import kr.suhsaechan.secbrief.advisory.dto.TodayResponse;
import kr.suhsaechan.secbrief.advisory.dto.TrendTopicResponse;
import kr.suhsaechan.secbrief.advisory.dto.WeeklyTrendResponse;
import kr.suhsaechan.secbrief.advisory.image.ServedArticleImage;
import kr.suhsaechan.secbrief.advisory.service.NewArticleCountsQueryService;
import kr.suhsaechan.secbrief.advisory.service.ArticleImageQueryService;
import kr.suhsaechan.secbrief.advisory.service.ArticleQueryService;
import kr.suhsaechan.secbrief.advisory.service.SourceQueryService;
import kr.suhsaechan.secbrief.advisory.service.TodayQueryService;
import kr.suhsaechan.secbrief.advisory.service.WeeklyTrendQueryService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.web.support.WebSecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 읽기 API 4개: {data} 감싸기, boolean 이름(is 접두사), 날짜 ISO, enum 이름, 오류 코드
 * 기사 대표 이미지: 응답의 imagePath, 이미지 응답 헤더(image/jpeg, 1년 캐시), 없음 404, 저장소 장애 502
 */
@WebMvcTest({TodayController.class, ArticleController.class, TrendController.class, SourceController.class})
@Import(WebSecurityTestConfig.class)
class AdvisoryApiControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private NewArticleCountsQueryService newArticleCountsQueryService;
    @MockitoBean
    private TodayQueryService todayQueryService;
    @MockitoBean
    private ArticleQueryService articleQueryService;
    @MockitoBean
    private ArticleImageQueryService articleImageQueryService;
    @MockitoBean
    private WeeklyTrendQueryService weeklyTrendQueryService;
    @MockitoBean
    private SourceQueryService sourceQueryService;

    @Test
    void returnsArticlesWrappedInDataWithBooleanFieldNames() throws Exception {
        given(articleQueryService.findArticles(any(), anyBoolean())).willReturn(new ArticlePageResponse(List.of(createNvdKevArticleResponse()), "c1"));

        mockMvc.perform(get("/api/v1/articles").param("kind", "VULNERABILITY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].publisherName").value("NVD"))
                .andExpect(jsonPath("$.data.items[0].title").value("CVE-2026-1111: Example remote code execution"))
                .andExpect(jsonPath("$.data.items[0].translatedTitle").value("CVE-2026-1111: 원격 코드 실행 예시"))
                .andExpect(jsonPath("$.data.items[0].isKev").value(true))
                .andExpect(jsonPath("$.data.items[0].isUrgent").value(true))
                .andExpect(jsonPath("$.data.items[0].isPublishedAtEstimated").value(false))
                .andExpect(jsonPath("$.data.items[0].publishedAt").value("2026-11-23T00:00:00Z"))
                .andExpect(jsonPath("$.data.items[0].cvssScore").value(9.8))
                .andExpect(jsonPath("$.data.items[0].importance").value("HEADLINE"))
                .andExpect(jsonPath("$.data.items[0].subjectName").value("Example"))
                .andExpect(jsonPath("$.data.items[0].sourceCode").value("NVD"))
                .andExpect(jsonPath("$.data.items[0].keywords[0]").value("Example"))
                .andExpect(jsonPath("$.data.items[0].keywords[1]").value("원격 코드 실행"))
                .andExpect(jsonPath("$.data.items[0].oneLine").value("Example에서 원격 코드 실행이 가능해요."))
                .andExpect(jsonPath("$.data.items[0].aiStatus").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].kev").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].imagePath").value("/api/v1/articles/1/image"))
                .andExpect(jsonPath("$.data.items[0].imageStatus").doesNotExist())
                .andExpect(jsonPath("$.data.nextCursor").value("c1"));
    }

    @Test
    void returnsPendingArticleWithOriginalTitle() throws Exception {
        ArticleResponse pending = new ArticleResponse(2L, ArticleKind.NEWS, ArticleRegion.OVERSEAS, "GENERAL",
                "Example breach report", null, "https://example.test/news/2", "The Hacker News",
                Instant.parse("2026-11-23T00:00:00Z"), false, null, null, null, false, false, null,
                ArticleImportance.ROUTINE, null, "THE_HACKER_NEWS", List.of(), null, null, null, null, null, false,
                null, false);
        given(articleQueryService.findArticles(any(), anyBoolean())).willReturn(new ArticlePageResponse(List.of(pending), null));

        mockMvc.perform(get("/api/v1/articles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].title").value("Example breach report"))
                .andExpect(jsonPath("$.data.items[0].translatedTitle").value(nullValue()))
                .andExpect(jsonPath("$.data.items[0].topic").value("GENERAL"))
                .andExpect(jsonPath("$.data.items[0].keywords").isEmpty())
                // 브리핑이 없는 기사: oneLine 은 이름은 있고 값이 null
                .andExpect(jsonPath("$.data.items[0]", org.hamcrest.Matchers.hasKey("oneLine")))
                .andExpect(jsonPath("$.data.items[0].oneLine").value(nullValue()))
                .andExpect(jsonPath("$.data.items[0].imagePath").value(nullValue()))
                .andExpect(jsonPath("$.data.nextCursor").value(nullValue()));
    }

    @Test
    void passesFiltersToService() throws Exception {
        given(articleQueryService.findArticles(any(), anyBoolean())).willReturn(new ArticlePageResponse(List.of(), null));

        mockMvc.perform(get("/api/v1/articles")
                        .param("kind", "NEWS").param("region", "DOMESTIC").param("topic", "SUPPLY_CHAIN")
                        .param("minimumImportance", "NOTABLE").param("sourceCode", "KISA_REPORT").param("keyword", "랜섬웨어")
                        .param("cursor", "abc").param("size", "5"))
                .andExpect(status().isOk());

        ArgumentCaptor<ArticleSearchCondition> captor = ArgumentCaptor.forClass(ArticleSearchCondition.class);
        verify(articleQueryService).findArticles(captor.capture(), anyBoolean());
        assertThat(captor.getValue()).isEqualTo(new ArticleSearchCondition(
                ArticleKind.NEWS, ArticleRegion.DOMESTIC, "SUPPLY_CHAIN",
                ArticleImportance.NOTABLE, "KISA_REPORT", "랜섬웨어", "abc", 5));
    }

    @Test
    void rejectsUnknownKindWithTypeMismatch() throws Exception {
        mockMvc.perform(get("/api/v1/articles").param("kind", "BLOG"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("TYPE_MISMATCH"));
    }

    @Test
    void returnsInvalidCursorErrorCode() throws Exception {
        given(articleQueryService.findArticles(any(), anyBoolean())).willThrow(new CustomException(ErrorCode.INVALID_CURSOR));

        mockMvc.perform(get("/api/v1/articles").param("cursor", "broken"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_CURSOR"));
    }

    @Test
    void returnsStoredImageAsJpegWithYearLongCache() throws Exception {
        byte[] jpegBytes = {(byte) 0xff, (byte) 0xd8, 1, 2, 3};
        ServedArticleImage servedImage = ServedArticleImage.of(jpegBytes);
        given(articleImageQueryService.findStoredImage(1L, null)).willReturn(servedImage);

        // 기사 응답이 알려 주는 경로 그대로 호출
        mockMvc.perform(get(ArticleResponse.toImagePath(1L)).accept("image/*"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(header().string("Cache-Control", "public, max-age=31536000, immutable"))
                .andExpect(header().string("ETag", servedImage.entityTag()))
                .andExpect(content().bytes(jpegBytes));
    }

    @Test
    void passesRequestedWidthAndAnswersNotModifiedForSameEntityTag() throws Exception {
        ServedArticleImage servedImage = ServedArticleImage.of(new byte[] {(byte) 0xff, (byte) 0xd8, 9});
        given(articleImageQueryService.findStoredImage(1L, 240)).willReturn(servedImage);

        // 같은 ETag 로 다시 물으면 본문 없이 304 (#134)
        mockMvc.perform(get("/api/v1/articles/1/image").param("width", "240")
                        .header("If-None-Match", servedImage.entityTag()))
                .andExpect(status().isNotModified())
                .andExpect(header().string("ETag", servedImage.entityTag()))
                .andExpect(content().bytes(new byte[0]));
    }

    @Test
    void returnsNotFoundWhenArticleHasNoStoredImage() throws Exception {
        given(articleImageQueryService.findStoredImage(2L, null)).willThrow(new CustomException(ErrorCode.RESOURCE_NOT_FOUND));

        mockMvc.perform(get("/api/v1/articles/2/image"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"))
                .andExpect(header().doesNotExist("Cache-Control"));
    }

    @Test
    void returnsJsonErrorEvenWhenClientAcceptsOnlyImages() throws Exception {
        given(articleImageQueryService.findStoredImage(2L, null)).willThrow(new CustomException(ErrorCode.RESOURCE_NOT_FOUND));

        mockMvc.perform(get("/api/v1/articles/2/image").accept("image/*"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void returnsImageStorageErrorWhenStorageFails() throws Exception {
        given(articleImageQueryService.findStoredImage(3L, null))
                .willThrow(new CustomException(ErrorCode.IMAGE_STORAGE_ERROR, "read failed : SocketTimeoutException"));

        mockMvc.perform(get("/api/v1/articles/3/image"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.errorCode").value("IMAGE_STORAGE_ERROR"));
    }

    @Test
    void rejectsNonNumericArticleIdWithTypeMismatch() throws Exception {
        mockMvc.perform(get("/api/v1/articles/abc/image"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("TYPE_MISMATCH"));
    }

    @Test
    void returnsTodayWithNullUrgentItem() throws Exception {
        given(todayQueryService.findToday()).willReturn(new TodayResponse(LocalDate.parse("2026-11-23"), null, 12, 40, null, List.of(), List.of()));

        mockMvc.perform(get("/api/v1/today"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.date").value("2026-11-23"))
                .andExpect(jsonPath("$.data.urgentItem").value(nullValue()))
                .andExpect(jsonPath("$.data.todayCount").value(12))
                .andExpect(jsonPath("$.data.weeklyCount").value(40));
    }

    @Test
    void returnsWeeklyTrendTopicsAsEnumNames() throws Exception {
        given(weeklyTrendQueryService.findWeeklyTrend()).willReturn(new WeeklyTrendResponse(LocalDate.parse("2026-11-23"),
                List.of(new TrendTopicResponse("SUPPLY_CHAIN", 3, 0, null))));

        mockMvc.perform(get("/api/v1/trends/weekly"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.weekStartDate").value("2026-11-23"))
                .andExpect(jsonPath("$.data.topics[0].topic").value("SUPPLY_CHAIN"))
                .andExpect(jsonPath("$.data.topics[0].changePercent").value(nullValue()));
    }

    @Test
    void returnsSources() throws Exception {
        given(sourceQueryService.findEnabledSources()).willReturn(List.of(new SourceStatusResponse("KISA", "KISA 보호나라",
                ArticleKind.ADVISORY, ArticleRegion.DOMESTIC, Instant.parse("2026-11-23T00:00:00Z"), CollectStatus.SUCCESS)));

        mockMvc.perform(get("/api/v1/sources"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].code").value("KISA"))
                .andExpect(jsonPath("$.data[0].lastStatus").value("SUCCESS"));
    }

    private static ArticleResponse createNvdKevArticleResponse() {
        return new ArticleResponse(1L, ArticleKind.VULNERABILITY, ArticleRegion.OVERSEAS, "REMOTE_ACCESS",
                "CVE-2026-1111: Example remote code execution", "CVE-2026-1111: 원격 코드 실행 예시",
                "https://nvd.nist.gov/vuln/detail/CVE-2026-1111", "NVD", Instant.parse("2026-11-23T00:00:00Z"), false,
                "CVE-2026-1111", new BigDecimal("9.8"), "3.1", true, true, ArticleResponse.toImagePath(1L),
                ArticleImportance.HEADLINE, "Example", "NVD", List.of("Example", "원격 코드 실행"),
                "Example에서 원격 코드 실행이 가능해요.", "network", null, null, "fortinet", true,
                Instant.parse("2026-11-29T03:00:00Z"), false);
    }
}
