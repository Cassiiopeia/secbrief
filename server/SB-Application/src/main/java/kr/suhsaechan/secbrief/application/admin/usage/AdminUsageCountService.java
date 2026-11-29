package kr.suhsaechan.secbrief.application.admin.usage;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 일별 집계 조회 (관리자 공유 링크·알림 기록 화면): 묶음 목록 > 오늘·최근 7일·최근 30일 건수 표 (기록 없는 묶음은 0)
 * 메모리 카운터는 1분마다 저장해 지금 막 생긴 건수는 1분쯤 늦게 보임
 */
@Service
@RequiredArgsConstructor
public class AdminUsageCountService {

    // 최근 7일·30일: 오늘 포함 (오늘 - 6일, 오늘 - 29일부터)
    private static final int RECENT_WEEK_DAYS = 7;
    private static final int RECENT_MONTH_DAYS = 30;
    private static final String SUM_BY_GROUP_SQL = """
            select usage_group,
                   coalesce(sum(request_count) filter (where usage_date = :today), 0) as today_count,
                   coalesce(sum(request_count) filter (where usage_date >= :weekStart), 0) as recent_7_days_count,
                   coalesce(sum(request_count), 0) as recent_30_days_count
              from api_usage_daily
             where usage_date >= :monthStart and usage_group in (:usageGroups)
             group by usage_group
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;
    private final Clock clock;

    public List<AdminUsageCountRow> summarize(List<ApiUsageGroup> usageGroups) {
        LocalDate today = SeoulCalendar.toSeoulDate(clock.instant());
        Map<String, Object> parameters = Map.of(
                "today", today,
                "weekStart", today.minusDays(RECENT_WEEK_DAYS - 1),
                "monthStart", today.minusDays(RECENT_MONTH_DAYS - 1),
                "usageGroups", usageGroups.stream().map(ApiUsageGroup::name).toList());
        Map<String, AdminUsageCountRow> rowByGroupName = new HashMap<>();
        namedParameterJdbcTemplate.query(SUM_BY_GROUP_SQL, parameters, resultSet -> {
            ApiUsageGroup usageGroup = ApiUsageGroup.valueOf(resultSet.getString("usage_group"));
            rowByGroupName.put(usageGroup.name(), new AdminUsageCountRow(usageGroup, usageGroup.getLabel(),
                    resultSet.getLong("today_count"), resultSet.getLong("recent_7_days_count"),
                    resultSet.getLong("recent_30_days_count")));
        });
        return usageGroups.stream()
                .map(usageGroup -> rowByGroupName.getOrDefault(usageGroup.name(),
                        new AdminUsageCountRow(usageGroup, usageGroup.getLabel(), 0, 0, 0)))
                .toList();
    }

    public List<AdminUsageCountRow> summarize(ApiUsageKind usageKind) {
        return summarize(ApiUsageGroup.groupsOf(usageKind));
    }
}
