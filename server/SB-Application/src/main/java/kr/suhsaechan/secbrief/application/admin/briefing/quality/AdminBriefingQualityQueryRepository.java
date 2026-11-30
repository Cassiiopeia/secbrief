package kr.suhsaechan.secbrief.application.admin.briefing.quality;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.summary.quality.BriefCheckScope;
import kr.suhsaechan.secbrief.advisory.summary.quality.BriefSuspicionKind;
import kr.suhsaechan.secbrief.common.review.ReviewItemStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 브리핑 품질 화면 조회 (읽기만): 숫자 4개, 출처별 의심률(주별), 사유별 수, 기사 1건의 마지막 점검 + 의심 근거
 * 의심 판정은 기사마다 마지막 점검 기록 기준 (다시 쓴 브리핑은 새 점검이 덮음)
 */
@Repository
@RequiredArgsConstructor
public class AdminBriefingQualityQueryRepository {

    // 출처별 표의 주 수 (이번 주 포함)
    public static final int WEEK_COUNT = 4;

    private static final String BRIEF_CONDITION = "a.summary_status = 'DONE' and coalesce(btrim(a.summary_one_line), '') <> ''";
    private static final String COUNTS_SQL = """
            select count(*) as brief_count,
                   count(*) filter (where a.summary_quality_checked_at is not null) as checked_count,
                   count(*) filter (where a.summary_hidden_at is not null) as hidden_count,
                   count(*) filter (where a.summary_quality_checked_at is not null and (
                       select c.suspicion_count from brief_quality_check c where c.article_id = a.id order by c.id desc limit 1) > 0)
                       as suspicious_count
              from article a
             where %s
            """.formatted(BRIEF_CONDITION);
    // 주 칸 (week0 = 가장 오래된 주): 점검 수·의심 수
    private static final String WEEK_COLUMN_FORMAT = """
            count(*) filter (where c.checked_at >= :weekStart%1$d and c.checked_at < :weekEnd%1$d) as week_check_%1$d,
            count(*) filter (where c.checked_at >= :weekStart%1$d and c.checked_at < :weekEnd%1$d and c.suspicion_count > 0)
                as week_suspicious_%1$d,
            """;
    private static final String SOURCE_ROW_SQL_FORMAT = """
            select c.source_code, coalesce(s.display_name, c.source_code) as display_name,
                   %s
                   count(*) as check_count,
                   count(*) filter (where c.suspicion_count > 0) as suspicious_count,
                   count(*) filter (where c.check_scope = :factsOnlyScope) as facts_only_count
              from brief_quality_check c
              left join source s on s.code = c.source_code
             where c.checked_at >= :since
             group by c.source_code, s.display_name
             order by suspicious_count desc, check_count desc, c.source_code
            """;
    private static final String KIND_ROW_SQL = """
            select kind_code, count(*) as check_count
              from brief_quality_check c, unnest(string_to_array(c.suspicion_kinds, ',')) as kind_code
             where c.checked_at >= :since
             group by kind_code
             order by check_count desc, kind_code
            """;
    private static final String LAST_CHECK_SQL = """
            select c.checked_at, c.check_scope, c.review_item_id, i.status as review_status
              from brief_quality_check c
              left join review_item i on i.id = c.review_item_id
             where c.article_id = :articleId
             order by c.id desc
             limit 1
            """;
    private static final String EVIDENCE_TEXT_SQL = """
            select e.sample_text from review_item_evidence e
             where e.item_id = :itemId and e.sample_text is not null
             order by e.first_seen_at, e.evidence_key
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public AdminBriefingQualityCounts loadCounts() {
        return namedParameterJdbcTemplate.queryForObject(COUNTS_SQL, Map.of(), (resultSet, rowNumber) ->
                new AdminBriefingQualityCounts(resultSet.getLong("brief_count"), resultSet.getLong("checked_count"),
                        resultSet.getLong("suspicious_count"), resultSet.getLong("hidden_count")));
    }

    /** 출처별 의심률: weekStarts = 주 시작 시각 WEEK_COUNT 개 (오래된 주부터), 마지막 주 끝은 now */
    public List<AdminBriefingQualitySourceRow> loadSourceRows(List<Instant> weekStarts, Instant now) {
        Map<String, Object> parameters = new HashMap<>();
        StringBuilder weekColumns = new StringBuilder();
        for (int weekIndex = 0; weekIndex < weekStarts.size(); weekIndex++) {
            weekColumns.append(WEEK_COLUMN_FORMAT.formatted(weekIndex));
            parameters.put("weekStart" + weekIndex, Timestamp.from(weekStarts.get(weekIndex)));
            Instant weekEnd = weekIndex + 1 < weekStarts.size() ? weekStarts.get(weekIndex + 1) : now;
            parameters.put("weekEnd" + weekIndex, Timestamp.from(weekEnd));
        }
        parameters.put("since", Timestamp.from(weekStarts.get(0)));
        parameters.put("factsOnlyScope", BriefCheckScope.FACTS_ONLY.name());
        int weekCount = weekStarts.size();
        return namedParameterJdbcTemplate.query(SOURCE_ROW_SQL_FORMAT.formatted(weekColumns), parameters,
                (resultSet, rowNumber) -> new AdminBriefingQualitySourceRow(resultSet.getString("source_code"),
                        resultSet.getString("display_name"), resultSet.getLong("check_count"),
                        resultSet.getLong("suspicious_count"), resultSet.getLong("facts_only_count"),
                        toWeeklyPercents(resultSet, weekCount)));
    }

    public List<AdminBriefingQualityKindRow> loadKindRows(Instant since) {
        return namedParameterJdbcTemplate.query(KIND_ROW_SQL, Map.of("since", Timestamp.from(since)),
                (resultSet, rowNumber) -> new AdminBriefingQualityKindRow(toKindLabel(resultSet.getString("kind_code")),
                        resultSet.getLong("check_count")));
    }

    /** 기사 1건의 마지막 점검 (없으면 빈 값) */
    public Optional<AdminBriefingQuality> findLastCheck(long articleId) {
        return namedParameterJdbcTemplate.query(LAST_CHECK_SQL, Map.of("articleId", articleId), (resultSet, rowNumber) -> {
            Long reviewItemId = (Long) resultSet.getObject("review_item_id");
            String reviewStatus = resultSet.getString("review_status");
            return new AdminBriefingQuality(resultSet.getTimestamp("checked_at").toInstant(),
                    toScopeLabel(resultSet.getString("check_scope")),
                    reviewItemId == null ? List.of() : loadEvidenceTexts(reviewItemId), reviewItemId,
                    reviewStatus == null ? null : ReviewItemStatus.valueOf(reviewStatus));
        }).stream().findFirst();
    }

    private List<String> loadEvidenceTexts(long reviewItemId) {
        return namedParameterJdbcTemplate.queryForList(EVIDENCE_TEXT_SQL, Map.of("itemId", reviewItemId), String.class);
    }

    private static List<Double> toWeeklyPercents(ResultSet resultSet, int weekCount) throws SQLException {
        List<Double> weeklyPercents = new ArrayList<>();
        for (int weekIndex = 0; weekIndex < weekCount; weekIndex++) {
            long weekCheckCount = resultSet.getLong("week_check_" + weekIndex);
            weeklyPercents.add(weekCheckCount == 0 ? null
                    : AdminBriefingQualityPercent.of(resultSet.getLong("week_suspicious_" + weekIndex), weekCheckCount));
        }
        return weeklyPercents;
    }

    // 사유 code > 화면 이름 (모르는 code 는 그대로)
    private static String toKindLabel(String kindCode) {
        try {
            return BriefSuspicionKind.valueOf(kindCode).getLabel();
        } catch (IllegalArgumentException exception) {
            return kindCode;
        }
    }

    private static String toScopeLabel(String scope) {
        return BriefCheckScope.FACTS_ONLY.name().equals(scope) ? "제목·사실 값만 대조" : "원문 글·사실 값 대조";
    }
}
