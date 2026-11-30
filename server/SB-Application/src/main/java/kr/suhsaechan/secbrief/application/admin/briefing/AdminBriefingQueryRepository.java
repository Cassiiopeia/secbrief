package kr.suhsaechan.secbrief.application.admin.briefing;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetchMethod;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * AI 브리핑 화면 숫자 조회: 상태별 수(전체·출처별), 최근 실패 기사, 요약·고쳐 쓰기 호출 수, 대응 모아보기 연결률
 * 상태 판정은 ArticleSummaryState 와 같게: 브리핑 = DONE + 한 줄 결론 있음, 이전 구조만 = DONE + 한 줄 결론 없음
 */
@Repository
@RequiredArgsConstructor
public class AdminBriefingQueryRepository {

    // 상태별 수 5개 (출처별 표·전체 공통 칸)
    private static final String STATUS_COUNT_COLUMNS = """
            count(*) filter (where a.summary_status = 'PENDING') as pending_count,
            count(*) filter (where a.summary_status = 'DONE' and coalesce(btrim(a.summary_one_line), '') <> '') as brief_count,
            count(*) filter (where a.summary_status = 'DONE' and coalesce(btrim(a.summary_one_line), '') = '') as legacy_only_count,
            count(*) filter (where a.summary_status = 'FAILED') as failed_count,
            count(*) filter (where a.summary_status = 'NONE') as no_input_count
            """;
    private static final String STATUS_COUNT_SQL = "select " + STATUS_COUNT_COLUMNS + " from article a";
    private static final String SOURCE_STATUS_COUNT_SQL = "select s.code, s.display_name, " + STATUS_COUNT_COLUMNS
            + " from source s left join article a on a.source_id = s.id where s.kind <> 'PAPER'"
            + " group by s.id, s.code, s.display_name order by s.id";
    private static final String RECENT_FAILURE_SQL = """
            select a.id, coalesce(a.translated_title, a.title) as title, s.code as source_code, s.display_name,
                   a.summary_attempt_count, a.summary_failure_reason, a.collected_at
              from article a
              join source s on s.id = a.source_id
             where a.summary_status = 'FAILED'
             order by a.id desc
             limit :limit
            """;
    private static final String CALL_COUNT_SQL = """
            select count(*) filter (where call_type = 'SUMMARY') as summary_call_count,
                   count(*) filter (where call_type = 'SUMMARY_REPAIR') as repair_call_count
              from ai_call_log
             where created_at >= :since and call_type in ('SUMMARY', 'SUMMARY_REPAIR')
            """;
    // 같은 CVE 의 공지 출처 글 (경보단계 글 제외, ResponseGuidePolicy 의 OFFICIAL 구역과 같은 출처 종류)
    private static final String RESPONSE_GUIDE_COVERAGE_SQL = """
            select count(*) as cve_article_count,
                   count(*) filter (where exists (
                       select 1
                         from article official
                         join source official_source on official_source.id = official.source_id
                        where official_source.kind = 'ADVISORY' and official_source.code <> :alertLevelSourceCode
                          and official.id <> a.id
                          and (upper(official.cve_id) = upper(a.cve_id) or official.title ilike '%' || a.cve_id || '%')
                   )) as linked_article_count
              from article a
              join source s on s.id = a.source_id
             where s.kind = 'VULNERABILITY' and a.cve_id is not null and a.collected_at >= :since
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public AdminBriefingStatusCounts countByStatus() {
        return namedParameterJdbcTemplate.queryForObject(STATUS_COUNT_SQL, Map.of(),
                (resultSet, rowNumber) -> toStatusCounts(resultSet));
    }

    public List<AdminBriefingSourceRow> countByStatusPerSource() {
        Set<String> refetchSourceCodes = SourceTextRefetchMethod.toSupportedSourceCodes();
        return namedParameterJdbcTemplate.query(SOURCE_STATUS_COUNT_SQL, Map.of(), (resultSet, rowNumber) -> {
            AdminBriefingStatusCounts counts = toStatusCounts(resultSet);
            String sourceCode = resultSet.getString("code");
            return new AdminBriefingSourceRow(sourceCode, resultSet.getString("display_name"), counts.briefCount(),
                    counts.legacyOnlyCount(), counts.pendingCount(), counts.failedCount(), counts.noInputCount(),
                    refetchSourceCodes.contains(sourceCode));
        });
    }

    public List<AdminBriefingFailureRow> findRecentFailures(int limit) {
        Set<String> refetchSourceCodes = SourceTextRefetchMethod.toSupportedSourceCodes();
        return namedParameterJdbcTemplate.query(RECENT_FAILURE_SQL, Map.of("limit", limit),
                (resultSet, rowNumber) -> new AdminBriefingFailureRow(resultSet.getLong("id"), resultSet.getString("title"),
                        resultSet.getString("display_name"), resultSet.getInt("summary_attempt_count"),
                        resultSet.getString("summary_failure_reason"),
                        toInstant(resultSet.getObject("collected_at", OffsetDateTime.class)),
                        refetchSourceCodes.contains(resultSet.getString("source_code"))));
    }

    public AdminBriefingCallStats countSummaryCalls(Instant since) {
        return namedParameterJdbcTemplate.queryForObject(CALL_COUNT_SQL, Map.of("since", toOffsetDateTime(since)),
                (resultSet, rowNumber) -> new AdminBriefingCallStats(resultSet.getLong("summary_call_count"),
                        resultSet.getLong("repair_call_count")));
    }

    public AdminResponseGuideCoverage measureResponseGuideCoverage(Instant since) {
        return namedParameterJdbcTemplate.queryForObject(RESPONSE_GUIDE_COVERAGE_SQL,
                Map.of("since", toOffsetDateTime(since), "alertLevelSourceCode", SourceCode.KISA_ALERT_LEVEL),
                (resultSet, rowNumber) -> new AdminResponseGuideCoverage(resultSet.getLong("cve_article_count"),
                        resultSet.getLong("linked_article_count")));
    }

    private static AdminBriefingStatusCounts toStatusCounts(ResultSet resultSet) throws SQLException {
        return new AdminBriefingStatusCounts(resultSet.getLong("pending_count"), resultSet.getLong("brief_count"),
                resultSet.getLong("legacy_only_count"), resultSet.getLong("failed_count"),
                resultSet.getLong("no_input_count"));
    }

    private static OffsetDateTime toOffsetDateTime(Instant instant) {
        return instant.atZone(SeoulCalendar.SEOUL).toOffsetDateTime();
    }

    private static Instant toInstant(OffsetDateTime offsetDateTime) {
        return offsetDateTime == null ? null : offsetDateTime.toInstant();
    }
}
