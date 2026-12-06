package kr.suhsaechan.secbrief.web.advisory;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import kr.suhsaechan.secbrief.advisory.constant.ArticleImportance;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.dto.WidgetSummaryResponse;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.service.WidgetSummaryQueryService;
import kr.suhsaechan.secbrief.web.support.ArticleTestWriter;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 홈 화면 위젯 요약 (DB, 고정 시계): 서울 자정 기준 오늘 긴급 수, 72시간 안 최근 긴급 1건, 철회 제외, 제목 선택 (#325)
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({ArticleTestWriter.class, WidgetSummaryQueryServiceTest.FixedClockConfig.class})
class WidgetSummaryQueryServiceTest extends PostgresContainerTestSupport {

    // 테스트마다 바꾸는 현재 시각
    private static final AtomicReference<Instant> NOW = new AtomicReference<>();

    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private WidgetSummaryQueryService widgetSummaryQueryService;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private ArticleTestWriter articleTestWriter;

    @BeforeEach
    void resetArticlesAndClock() {
        articleRepository.deleteAll();
        // 11-24 01:30 KST: 서울 오늘 시작 = 11-23 15:00Z
        NOW.set(Instant.parse("2026-11-23T16:30:00Z"));
    }

    @Test
    void emptyWhenNoUrgentArticle() {
        articleTestWriter.saveNews(NOW.get().minus(Duration.ofHours(1)), "GENERAL");

        WidgetSummaryResponse summary = widgetSummaryQueryService.findWidgetSummary();

        assertThat(summary.urgentTodayCount()).isZero();
        assertThat(summary.latestUrgent()).isNull();
    }

    @Test
    void countsOnlyUrgentArticlesAfterSeoulMidnight() {
        // 오늘 시작(15:00Z) 직후 2건은 세고, 직전 1건과 긴급이 아닌 1건은 세지 않음
        saveUrgent(Instant.parse("2026-11-23T15:10:00Z"));
        saveUrgent(Instant.parse("2026-11-23T16:00:00Z"));
        saveUrgent(Instant.parse("2026-11-23T14:50:00Z"));
        articleTestWriter.saveNews(Instant.parse("2026-11-23T16:00:00Z"), "GENERAL");

        assertThat(widgetSummaryQueryService.findWidgetSummary().urgentTodayCount()).isEqualTo(2);
    }

    @Test
    void latestUrgentIsNewestWithinSeventyTwoHoursEvenWhenTodayCountIsZero() {
        // 어제 낮 긴급 1건: 오늘 수는 0, 72시간 안이라 최근 1건으로는 나옴
        Article yesterdayUrgent = saveUrgent(NOW.get().minus(Duration.ofHours(20)));
        saveUrgent(NOW.get().minus(Duration.ofHours(40)));

        WidgetSummaryResponse summary = widgetSummaryQueryService.findWidgetSummary();

        assertThat(summary.urgentTodayCount()).isZero();
        assertThat(summary.latestUrgent().id()).isEqualTo(yesterdayUrgent.getId());
    }

    @Test
    void latestUrgentIsNullAfterSeventyTwoHours() {
        saveUrgent(NOW.get().minus(Duration.ofHours(73)));

        assertThat(widgetSummaryQueryService.findWidgetSummary().latestUrgent()).isNull();
    }

    @Test
    void withdrawnUrgentArticleIsExcludedFromCountAndLatest() {
        // 둘 다 서울 오늘(15:00Z 이후) 안: 지금 16:30Z 의 40분 전·20분 전
        Article visibleUrgent = saveUrgent(NOW.get().minus(Duration.ofMinutes(40)));
        Article withdrawnUrgent = saveUrgent(NOW.get().minus(Duration.ofMinutes(20)));
        jdbcTemplate.update("update article set withdrawn_at = now() where id = ?", withdrawnUrgent.getId());

        WidgetSummaryResponse summary = widgetSummaryQueryService.findWidgetSummary();

        assertThat(summary.urgentTodayCount()).isEqualTo(1);
        assertThat(summary.latestUrgent().id()).isEqualTo(visibleUrgent.getId());
    }

    @Test
    void titleUsesTranslatedTitleWhenPresentOtherwiseOriginalTitle() {
        Article translatedUrgent = saveUrgent(NOW.get().minus(Duration.ofHours(1)));
        translatedUrgent.applyAiAnalysis("VULNERABILITY", "원격 코드 실행 취약점", ArticleImportance.ROUTINE, null);
        articleRepository.save(translatedUrgent);

        assertThat(widgetSummaryQueryService.findWidgetSummary().latestUrgent().title()).isEqualTo("원격 코드 실행 취약점");

        // 한국어 제목이 없는 더 새로운 긴급 기사는 원문 제목
        Article untranslatedUrgent = saveUrgent(NOW.get().minus(Duration.ofMinutes(10)));

        assertThat(widgetSummaryQueryService.findWidgetSummary().latestUrgent().title())
                .isEqualTo(untranslatedUrgent.getTitle());
    }

    private Article saveUrgent(Instant publishedAt) {
        return articleTestWriter.saveArticle(publishedAt, ArticleKind.VULNERABILITY, ArticleRegion.OVERSEAS, "GENERAL", true);
    }

    @TestConfiguration
    static class FixedClockConfig {

        // NOW 를 읽는 시계 (테스트마다 시각 변경)
        @Bean
        @Primary
        Clock testClock() {
            return new Clock() {
                @Override
                public ZoneId getZone() {
                    return ZoneOffset.UTC;
                }

                @Override
                public Clock withZone(ZoneId zone) {
                    return this;
                }

                @Override
                public Instant instant() {
                    return NOW.get();
                }
            };
        }
    }
}
