package kr.suhsaechan.secbrief.application.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * 검색어 메모리 집계: 정규화 키로 모음, 0건·바로 다시 검색, 개인 식별 값 거름, 꺼내면 0, 되돌리기
 */
class SearchQueryStatsCounterTest {

    // 서울 2026-11-29 09:00
    private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 29);

    private final SearchQueryStatsCounter counter = new SearchQueryStatsCounter(Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void groupsByNormalizedKeyAndCountsZeroAndRefined() {
        counter.record("Node.js 취약점", 0, null);
        counter.record("nodejs  취약점", 3, null);
        counter.record("npm 공급망", 0, "node.js 취약점");
        // 입력 중 앞부분 (아파 > 아파치) 은 바로 다시 검색 아님
        counter.record("아파치", 2, "아파");

        Map<SearchQueryDayKey, SearchQueryDayCount> drained = counter.drain();

        assertThat(drained.get(new SearchQueryDayKey(TODAY, "nodejs취약점")))
                .isEqualTo(new SearchQueryDayCount("node.js 취약점", 2, 1, 1));
        assertThat(drained.get(new SearchQueryDayKey(TODAY, "npm공급망"))).isEqualTo(new SearchQueryDayCount("npm 공급망", 1, 1, 0));
        assertThat(drained.get(new SearchQueryDayKey(TODAY, "아파치")).refinedCount()).isZero();
        assertThat(drained).doesNotContainKey(new SearchQueryDayKey(TODAY, "아파"));
        assertThat(counter.drain()).isEmpty();
    }

    @Test
    void skipsPersonalInformationAndRestoresUnsaved() {
        counter.record("me@example.com", 0, null);
        counter.record("주민 900101-1234567", 0, null);
        counter.record("10.0.0.1 접속", 0, null);
        counter.record("랜섬웨어", 0, "me@example.com");
        assertThat(counter.drain()).containsOnlyKeys(new SearchQueryDayKey(TODAY, "랜섬웨어"));

        SearchQueryDayKey dayKey = new SearchQueryDayKey(TODAY, "랜섬웨어");
        counter.restore(dayKey, new SearchQueryDayCount("랜섬웨어", 2, 1, 0));
        assertThat(counter.drain()).containsEntry(dayKey, new SearchQueryDayCount("랜섬웨어", 2, 1, 0));
    }

    @Test
    void keepsCveIdsAndDateLikeNumbers() {
        assertThat(SearchQueryNormalizer.hasPersonalInformation("CVE-2026-123456")).isFalse();
        assertThat(SearchQueryNormalizer.hasPersonalInformation("2026.11.29 패치")).isFalse();
        assertThat(SearchQueryNormalizer.hasPersonalInformation("010 1234 5678")).isTrue();
        assertThat(SearchQueryNormalizer.toDisplayQuery("  Apache   Struts ")).isEqualTo("apache struts");
    }
}
