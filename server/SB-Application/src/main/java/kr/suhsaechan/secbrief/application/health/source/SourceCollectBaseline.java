package kr.suhsaechan.secbrief.application.health.source;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;

/**
 * 출처 1곳의 평소 게시 패턴 (#167): 요일별 하루 평균, 시간대 비중, 학습 중 여부 > 기간의 기대 건수
 * 요일 평균은 전체 평균 쪽으로 당김 (기록이 적은 요일의 우연), 시간대는 서로 다른 시각이 적으면 고르게 (날짜만 주는 출처)
 */
public final class SourceCollectBaseline {

    // 기준선 기간 (최근 8주), 이보다 짧은 출처는 학습 중
    public static final int BASELINE_DAYS = 56;
    public static final int MINIMUM_LEARNING_DAYS = 7;
    // 요일 평균을 전체 평균으로 당기는 가상 날 수, 시간대 비중 가상 건수 (시간마다 1건)
    private static final double DAY_OF_WEEK_PRIOR_DAYS = 2;
    private static final double HOUR_PRIOR_COUNT = 1;
    // 시간대 비중을 쓰는 최소 서로 다른 시각 수, 비중 상하한
    private static final int MINIMUM_DISTINCT_HOUR_COUNT = 6;
    private static final double MINIMUM_HOUR_WEIGHT = 0.2;
    private static final double MAXIMUM_HOUR_WEIGHT = 3;
    private static final int HOURS_PER_DAY = 24;
    private static final int DAYS_PER_WEEK = 7;
    // 요일 평균을 믿는 최소 표본 (그 요일 날 수), 미만이면 그 요일에 걸친 판정은 쉼 (#316)
    public static final int MINIMUM_DAY_SAMPLE_COUNT = 3;

    private final double[] dailyAverageByDayOfWeek;
    private final double[] hourWeights;
    private final int[] dayCountByDayOfWeek;
    private final int observedDayCount;
    private final long articleCount;

    private SourceCollectBaseline(double[] dailyAverageByDayOfWeek, double[] hourWeights, int[] dayCountByDayOfWeek,
                                  int observedDayCount, long articleCount) {
        this.dailyAverageByDayOfWeek = dailyAverageByDayOfWeek;
        this.hourWeights = hourWeights;
        this.dayCountByDayOfWeek = dayCountByDayOfWeek;
        this.observedDayCount = observedDayCount;
        this.articleCount = articleCount;
    }

    /**
     * 기준선 계산: 기간 [첫 게시일 또는 56일 전, 오늘 0시) 의 요일별 날 수 > 요일 평균(전체 평균으로 당김) > 시간대 비중
     * firstPublishedAt: 그 출처의 첫 게시 시각 (없으면 null: 학습 중, 기대 0)
     */
    public static SourceCollectBaseline calculate(List<PublishedHourCount> hourCounts, Instant firstPublishedAt, Instant now) {
        LocalDate today = SeoulCalendar.toSeoulDate(now);
        LocalDate earliestDate = today.minusDays(BASELINE_DAYS);
        LocalDate startDate = firstPublishedAt == null ? today : laterOf(earliestDate, SeoulCalendar.toSeoulDate(firstPublishedAt));
        int[] dayCountByDayOfWeek = new int[DAYS_PER_WEEK];
        for (LocalDate date = startDate; date.isBefore(today); date = date.plusDays(1)) {
            dayCountByDayOfWeek[date.getDayOfWeek().getValue() - 1]++;
        }
        int observedDayCount = Arrays.stream(dayCountByDayOfWeek).sum();

        long[] articleCountByDayOfWeek = new long[DAYS_PER_WEEK];
        long[] articleCountByHour = new long[HOURS_PER_DAY];
        hourCounts.forEach(hourCount -> {
            articleCountByDayOfWeek[hourCount.isoDayOfWeek() - 1] += hourCount.articleCount();
            articleCountByHour[hourCount.hourOfDay()] += hourCount.articleCount();
        });
        long articleCount = Arrays.stream(articleCountByHour).sum();
        double overallDailyAverage = observedDayCount == 0 ? 0 : (double) articleCount / observedDayCount;

        // 요일 평균 = (그 요일 건수 + 2 x 전체 평균) / (그 요일 날 수 + 2)
        double[] dailyAverageByDayOfWeek = new double[DAYS_PER_WEEK];
        for (int index = 0; index < DAYS_PER_WEEK; index++) {
            dailyAverageByDayOfWeek[index] = (articleCountByDayOfWeek[index] + DAY_OF_WEEK_PRIOR_DAYS * overallDailyAverage)
                    / (dayCountByDayOfWeek[index] + DAY_OF_WEEK_PRIOR_DAYS);
        }
        return new SourceCollectBaseline(dailyAverageByDayOfWeek, toHourWeights(articleCountByHour, articleCount),
                dayCountByDayOfWeek, observedDayCount, articleCount);
    }

    // 시간대 비중 = 24 x (그 시간 건수 + 1) / (전체 + 24), 0.2 ~ 3 (서로 다른 시각이 6개 미만이면 모두 1)
    private static double[] toHourWeights(long[] articleCountByHour, long articleCount) {
        double[] hourWeights = new double[HOURS_PER_DAY];
        long distinctHourCount = Arrays.stream(articleCountByHour).filter(count -> count > 0).count();
        if (distinctHourCount < MINIMUM_DISTINCT_HOUR_COUNT) {
            Arrays.fill(hourWeights, 1);
            return hourWeights;
        }
        double weightSum = 0;
        for (int hour = 0; hour < HOURS_PER_DAY; hour++) {
            double weight = HOURS_PER_DAY * (articleCountByHour[hour] + HOUR_PRIOR_COUNT)
                    / (articleCount + HOURS_PER_DAY * HOUR_PRIOR_COUNT);
            hourWeights[hour] = Math.min(MAXIMUM_HOUR_WEIGHT, Math.max(MINIMUM_HOUR_WEIGHT, weight));
            weightSum += hourWeights[hour];
        }
        // 자른 뒤 합을 24 로 맞춤 (하루 기대 건수가 요일 평균과 같게)
        for (int hour = 0; hour < HOURS_PER_DAY; hour++) {
            hourWeights[hour] = hourWeights[hour] * HOURS_PER_DAY / weightSum;
        }
        return hourWeights;
    }

    public boolean isLearning() {
        return observedDayCount < MINIMUM_LEARNING_DAYS;
    }

    /** 기간 [from, to) 이 걸친 서울 요일마다 기록된 날이 MINIMUM_DAY_SAMPLE_COUNT 이상인지 (부족하면 그 기간 판정을 쉼) */
    public boolean hasEnoughDaySamples(Instant from, Instant to) {
        if (from == null || !from.isBefore(to)) {
            return true;
        }
        LocalDate lastDate = SeoulCalendar.toSeoulDate(to.minusMillis(1));
        for (LocalDate date = SeoulCalendar.toSeoulDate(from); !date.isAfter(lastDate); date = date.plusDays(1)) {
            if (dayCountByDayOfWeek[date.getDayOfWeek().getValue() - 1] < MINIMUM_DAY_SAMPLE_COUNT) {
                return false;
            }
        }
        return true;
    }

    public int observedDayCount() {
        return observedDayCount;
    }

    public long articleCount() {
        return articleCount;
    }

    public double dailyAverageOf(DayOfWeek dayOfWeek) {
        return dailyAverageByDayOfWeek[dayOfWeek.getValue() - 1];
    }

    /** 하루 기대 건수 (그날 요일 평균) */
    public double expectedCountOn(LocalDate date) {
        return dailyAverageOf(date.getDayOfWeek());
    }

    /**
     * 기간 [from, to) 기대 건수: 서울 1시간 칸마다 (그날 요일 평균 / 24 x 그 시간 비중), 걸친 칸은 걸친 비율만큼
     */
    public double expectedCount(Instant from, Instant to) {
        if (from == null || !from.isBefore(to)) {
            return 0;
        }
        double expectedCount = 0;
        ZonedDateTime slotStart = from.atZone(SeoulCalendar.SEOUL).truncatedTo(ChronoUnit.HOURS);
        while (slotStart.toInstant().isBefore(to)) {
            ZonedDateTime slotEnd = slotStart.plusHours(1);
            Instant overlapStart = laterOf(from, slotStart.toInstant());
            Instant overlapEnd = slotEnd.toInstant().isBefore(to) ? slotEnd.toInstant() : to;
            double overlapRatio = (double) ChronoUnit.SECONDS.between(overlapStart, overlapEnd) / ChronoUnit.HOURS.getDuration().toSeconds();
            expectedCount += dailyAverageOf(slotStart.getDayOfWeek()) / HOURS_PER_DAY
                    * hourWeights[slotStart.getHour()] * overlapRatio;
            slotStart = slotEnd;
        }
        return expectedCount;
    }

    private static LocalDate laterOf(LocalDate left, LocalDate right) {
        return left.isAfter(right) ? left : right;
    }

    private static Instant laterOf(Instant left, Instant right) {
        return left.isAfter(right) ? left : right;
    }
}
