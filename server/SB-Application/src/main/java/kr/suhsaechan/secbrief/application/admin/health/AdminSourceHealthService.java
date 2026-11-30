package kr.suhsaechan.secbrief.application.admin.health;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.health.HealthCheckPreview;
import kr.suhsaechan.secbrief.application.health.HealthCheckRunner;
import kr.suhsaechan.secbrief.application.health.source.SourceCollectBaseline;
import kr.suhsaechan.secbrief.application.health.source.SourceDailyCollectCount;
import kr.suhsaechan.secbrief.application.health.source.SourceHealthMonitor;
import kr.suhsaechan.secbrief.application.health.source.SourceHealthQueryRepository;
import kr.suhsaechan.secbrief.application.health.source.SourceHealthSnapshotLoader;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 출처 상태 화면 조회: 출처 찾기(code) > 기준선 > 감시 항목별 지금 판정 (출처 감시만) > 최근 14일 집계 + 기대 건수 > 감지 기록
 */
@Service
@RequiredArgsConstructor
public class AdminSourceHealthService {

    // 그래프 일 수 (오늘 포함), 감지 기록 행 수
    public static final int CHART_DAY_COUNT = 14;
    private static final int INCIDENT_HISTORY_LIMIT = 30;

    private final SourceRepository sourceRepository;
    private final SourceHealthSnapshotLoader sourceHealthSnapshotLoader;
    private final SourceHealthQueryRepository sourceHealthQueryRepository;
    private final HealthCheckRunner healthCheckRunner;
    private final AdminHealthService adminHealthService;
    private final Clock clock;

    public AdminSourceHealthDetail loadDetail(String sourceCode) {
        Source source = sourceRepository.findByCode(sourceCode)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND, "source=" + sourceCode));
        Instant now = clock.instant();
        SourceCollectBaseline baseline = sourceHealthSnapshotLoader.loadBaseline(source.getId(), now);
        List<HealthCheckPreview> sourcePreviews = healthCheckRunner.previewTarget(source.getCode()).stream()
                .filter(preview -> preview.monitor() instanceof SourceHealthMonitor)
                .toList();
        return new AdminSourceHealthDetail(source.getId(), source.getCode(), source.getDisplayName(),
                source.getIntervalMinutes(), source.isEnabled(), baseline.isLearning(), baseline.observedDayCount(),
                baseline.articleCount(), toWeekdayRows(baseline), sourcePreviews, loadDayRows(source.getId(), baseline, now),
                adminHealthService.findIncidentHistory(source.getCode(), INCIDENT_HISTORY_LIMIT));
    }

    // 오늘 포함 14일, 수집이 없던 날은 0 (오늘 기대 건수는 지금까지만)
    private List<AdminSourceHealthDayRow> loadDayRows(long sourceId, SourceCollectBaseline baseline, Instant now) {
        LocalDate today = SeoulCalendar.toSeoulDate(now);
        LocalDate firstDate = today.minusDays(CHART_DAY_COUNT - 1L);
        Map<LocalDate, SourceDailyCollectCount> countByDate = sourceHealthQueryRepository.findDailyCollectCounts(sourceId,
                firstDate.atStartOfDay(SeoulCalendar.SEOUL).toInstant());
        return IntStream.range(0, CHART_DAY_COUNT)
                .mapToObj(firstDate::plusDays)
                .map(date -> {
                    SourceDailyCollectCount dayCount = countByDate.getOrDefault(date, SourceDailyCollectCount.empty(date));
                    Instant dayStart = date.atStartOfDay(SeoulCalendar.SEOUL).toInstant();
                    Instant dayEnd = date.equals(today) ? now : date.plusDays(1).atStartOfDay(SeoulCalendar.SEOUL).toInstant();
                    return new AdminSourceHealthDayRow(date, dayCount.newCount(),
                            roundToOneDecimal(baseline.expectedCount(dayStart, dayEnd)), dayCount.failureCount(),
                            dayCount.fetchedCount(), dayCount.rejectedCount());
                })
                .toList();
    }

    private static List<AdminSourceHealthWeekdayRow> toWeekdayRows(SourceCollectBaseline baseline) {
        return Arrays.stream(DayOfWeek.values())
                .map(dayOfWeek -> new AdminSourceHealthWeekdayRow(dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.KOREAN),
                        roundToOneDecimal(baseline.dailyAverageOf(dayOfWeek))))
                .toList();
    }

    private static double roundToOneDecimal(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
