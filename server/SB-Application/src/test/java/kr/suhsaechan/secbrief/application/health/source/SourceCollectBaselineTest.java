package kr.suhsaechan.secbrief.application.health.source;

import static kr.suhsaechan.secbrief.application.health.source.SourceHealthFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 기준선: 요일 평균(전체 평균으로 당김), 시간대 비중(날짜만 주는 출처는 고르게), 학습 중, 걸친 시간 칸 비율
 */
class SourceCollectBaselineTest {

    @Test
    void uniformPublishingGivesDailyAverageAndHourlyExpectation() {
        SourceCollectBaseline baseline = SourceHealthFixtures.uniformBaseline(48);

        assertThat(baseline.isLearning()).isFalse();
        assertThat(baseline.observedDayCount()).isEqualTo(SourceCollectBaseline.BASELINE_DAYS);
        assertThat(baseline.dailyAverageOf(DayOfWeek.MONDAY)).isCloseTo(48, within(0.5));
        // 6시간 = 하루의 1/4
        assertThat(baseline.expectedCount(NOW.minus(Duration.ofHours(6)), NOW)).isCloseTo(12, within(0.2));
        // 30분은 걸친 칸 비율만큼
        assertThat(baseline.expectedCount(NOW.minus(Duration.ofMinutes(30)), NOW)).isCloseTo(1, within(0.05));
    }

    @Test
    void dateOnlySourceSpreadsEvenlyOverHours() {
        // 게시 시각이 모두 00시 (KISA·KEV 처럼 날짜만 줌): 하루 10건
        List<PublishedHourCount> hourCounts = new ArrayList<>();
        for (int day = 1; day <= 7; day++) {
            hourCounts.add(new PublishedHourCount(day, 0, 80));
        }
        SourceCollectBaseline baseline = SourceCollectBaseline.calculate(hourCounts, NOW.minus(Duration.ofDays(90)), NOW);

        // 시간대가 1개뿐이라 비중을 쓰지 않음: 오후 3시간도 하루의 1/8
        assertThat(baseline.expectedCount(NOW.minus(Duration.ofHours(3)), NOW)).isCloseTo(10.0 / 8, within(0.05));
    }

    @Test
    void weekdayAveragePulledTowardOverallAverage() {
        // 월요일에만 56건 (8일 x 7건), 다른 요일 0건
        SourceCollectBaseline baseline = SourceCollectBaseline.calculate(List.of(new PublishedHourCount(1, 9, 56)),
                NOW.minus(Duration.ofDays(90)), NOW);

        // 월 = (56 + 2 x 1) / (8 + 2) = 5.8, 화 = (0 + 2) / 10 = 0.2
        assertThat(baseline.dailyAverageOf(DayOfWeek.MONDAY)).isCloseTo(5.8, within(0.01));
        assertThat(baseline.dailyAverageOf(DayOfWeek.TUESDAY)).isCloseTo(0.2, within(0.01));
    }

    @Test
    void shortHistoryIsLearningAndNoArticlesExpectsNothing() {
        assertThat(SourceHealthFixtures.learningBaseline().isLearning()).isTrue();

        SourceCollectBaseline emptyBaseline = SourceCollectBaseline.calculate(List.of(), null, NOW);
        assertThat(emptyBaseline.isLearning()).isTrue();
        assertThat(emptyBaseline.expectedCount(Instant.EPOCH, NOW)).isZero();
    }
}
