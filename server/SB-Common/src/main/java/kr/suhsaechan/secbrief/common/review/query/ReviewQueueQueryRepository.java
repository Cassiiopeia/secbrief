package kr.suhsaechan.secbrief.common.review.query;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.common.review.ReviewItemStatus;
import kr.suhsaechan.secbrief.common.review.ReviewKind;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 검토 큐 조회 (읽기만, 모든 종류 공통): 종류별 대기·추천 수, 대상 목록 + 근거 예시, 처리 기록
 * 근거 예시: 기사 근거는 기사 제목(번역 제목 먼저, 최근 게시 순), 그 밖은 근거 예시 글(최근 본 순)
 */
@Repository
@RequiredArgsConstructor
public class ReviewQueueQueryRepository {

    // 대상마다 예시 수
    private static final int SAMPLE_COUNT = 3;
    private static final String SAMPLE_DELIMITER = "\n";

    private static final String KIND_SUMMARY_SQL = """
            select k.code, k.name, k.short_name, k.description, k.evidence_label, k.evidence_unit,
                   k.recommend_evidence_count, k.ignore_days, k.is_enabled, k.admin_path,
                   count(i.id) filter (where i.status = :pendingStatus) as pending_count,
                   count(i.id) filter (where i.status = :pendingStatus and i.evidence_count >= k.recommend_evidence_count)
                       as recommended_count
              from review_kind k
              left join review_item i on i.kind_code = k.code
             group by k.id
             order by k.display_order, k.code
            """;

    private static final String ITEM_SQL = """
            select i.id, i.kind_code, k.short_name, k.evidence_unit, k.recommend_evidence_count, k.ignore_days, i.target_key, i.display_name, i.origin,
                   i.status, i.resolution_action, i.resolved_target, i.resolved_by, i.evidence_count, i.first_seen_at,
                   i.last_seen_at, i.resolved_at, i.ignored_until,
                   (select string_agg(sample.text, :sampleDelimiter) from (
                        select coalesce(a.translated_title, a.title, e.sample_text) as text
                          from review_item_evidence e
                          left join article a on a.id = e.article_id
                         where e.item_id = i.id and coalesce(a.translated_title, a.title, e.sample_text) is not null
                         order by coalesce(a.published_at, e.last_seen_at) desc
                         limit :sampleCount) sample) as sample_texts
              from review_item i
              join review_kind k on k.code = i.kind_code
             where i.kind_code in (:kindCodes) and i.status in (:statuses)
             order by %s
             limit :limit
            """;
    // 대기: 근거 많은 순 > 최근 본 순, 처리함: 최근 처리 순
    private static final String PENDING_ORDER = "i.evidence_count desc, i.last_seen_at desc, i.id desc";
    private static final String RESOLVED_ORDER = "i.resolved_at desc nulls last, i.id desc";

    private static final String ACTION_LOG_SQL = """
            select l.id, l.item_id, i.display_name, l.kind_code, k.short_name, l.action, l.actor, l.resolved_target,
                   l.detail, l.created_at
              from review_action_log l
              join review_item i on i.id = l.item_id
              join review_kind k on k.code = l.kind_code
             where l.kind_code in (:kindCodes)
             order by l.id desc
             limit :limit
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public List<ReviewKindSummary> loadKindSummaries() {
        return namedParameterJdbcTemplate.query(KIND_SUMMARY_SQL, Map.of("pendingStatus", ReviewItemStatus.PENDING.name()),
                (resultSet, rowNumber) -> new ReviewKindSummary(resultSet.getString("code"), resultSet.getString("name"),
                        resultSet.getString("short_name"), resultSet.getString("description"),
                        resultSet.getString("evidence_label"), resultSet.getString("evidence_unit"),
                        resultSet.getInt("recommend_evidence_count"), (Integer) resultSet.getObject("ignore_days"),
                        resultSet.getBoolean("is_enabled"),
                        ReviewKind.toAdminPath(resultSet.getString("code"), resultSet.getString("admin_path")),
                        resultSet.getLong("pending_count"), resultSet.getLong("recommended_count")));
    }

    public List<ReviewItemRow> loadPendingItems(Collection<String> kindCodes, int limit) {
        return loadItems(kindCodes, List.of(ReviewItemStatus.PENDING), PENDING_ORDER, limit);
    }

    /** 처리·무시한 대상 (최근 처리 순) */
    public List<ReviewItemRow> loadResolvedItems(Collection<String> kindCodes, int limit) {
        return loadItems(kindCodes, List.of(ReviewItemStatus.RESOLVED, ReviewItemStatus.IGNORED), RESOLVED_ORDER, limit);
    }

    public List<ReviewActionLogRow> loadActionLogs(Collection<String> kindCodes, int limit) {
        if (kindCodes.isEmpty()) {
            return List.of();
        }
        return namedParameterJdbcTemplate.query(ACTION_LOG_SQL, Map.of("kindCodes", kindCodes, "limit", limit),
                (resultSet, rowNumber) -> new ReviewActionLogRow(resultSet.getLong("id"), resultSet.getLong("item_id"),
                        resultSet.getString("display_name"), resultSet.getString("kind_code"),
                        resultSet.getString("short_name"), resultSet.getString("action"), null,
                        resultSet.getString("actor"), resultSet.getString("resolved_target"),
                        resultSet.getString("detail"), toInstant(resultSet.getTimestamp("created_at"))));
    }

    private List<ReviewItemRow> loadItems(Collection<String> kindCodes, List<ReviewItemStatus> statuses, String orderClause,
                                          int limit) {
        if (kindCodes.isEmpty()) {
            return List.of();
        }
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("kindCodes", kindCodes);
        parameters.put("statuses", statuses.stream().map(Enum::name).toList());
        parameters.put("sampleDelimiter", SAMPLE_DELIMITER);
        parameters.put("sampleCount", SAMPLE_COUNT);
        parameters.put("limit", limit);
        return namedParameterJdbcTemplate.query(ITEM_SQL.formatted(orderClause), parameters,
                (resultSet, rowNumber) -> toItemRow(resultSet));
    }

    private static ReviewItemRow toItemRow(ResultSet resultSet) throws SQLException {
        String sampleTexts = resultSet.getString("sample_texts");
        return new ReviewItemRow(resultSet.getLong("id"), resultSet.getString("kind_code"), resultSet.getString("short_name"),
                resultSet.getString("evidence_unit"), resultSet.getInt("recommend_evidence_count"),
                (Integer) resultSet.getObject("ignore_days"), resultSet.getString("target_key"), resultSet.getString("display_name"), resultSet.getString("origin"),
                ReviewItemStatus.valueOf(resultSet.getString("status")), resultSet.getString("resolution_action"),
                resultSet.getString("resolved_target"), resultSet.getString("resolved_by"), resultSet.getLong("evidence_count"),
                sampleTexts == null ? List.of() : Arrays.asList(sampleTexts.split(SAMPLE_DELIMITER)),
                toInstant(resultSet.getTimestamp("first_seen_at")), toInstant(resultSet.getTimestamp("last_seen_at")),
                toInstant(resultSet.getTimestamp("resolved_at")), toInstant(resultSet.getTimestamp("ignored_until")));
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
