package kr.suhsaechan.secbrief.application.admin.paper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus;
import kr.suhsaechan.secbrief.common.review.ReviewItemStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 논문 관리자 화면 조회 (읽기만): 숫자 카드 한 번에, 조건 목록·건수, 출처별·분야별 논문 수, 대표 논문 링크
 */
@Repository
@RequiredArgsConstructor
public class AdminPaperQueryRepository {

    private static final String OVERVIEW_SQL = """
            select
                count(*) as total_count,
                count(*) filter (where summary_status = 'PENDING') as pending_count,
                count(*) filter (where summary_status = 'DONE') as done_count,
                count(*) filter (where summary_status = 'FAILED') as failed_count,
                count(*) filter (where summary_status = 'NO_ABSTRACT') as no_abstract_count,
                count(*) filter (where hidden_at is not null) as hidden_count,
                count(*) filter (where collected_at >= :todayStart) as collected_today_count,
                (select count(*) from review_item where kind_code = :reviewKindCode and status = :pendingStatus) as open_review_count
            from paper
            """;

    private static final String ROW_SELECT_SQL = """
            select p.id, p.title, coalesce(p.translated_title, p.title) as display_title, p.venue_name, p.topic_code,
                   t.name as topic_name, p.summary_status, p.summary_attempt_count, p.summary_failure_reason,
                   p.hidden_at is not null as is_hidden, p.published_at, p.collected_at, p.landing_url,
                   s.code as source_code, s.display_name as source_name
              from paper p
              join source s on s.id = p.source_id
              left join paper_topic t on t.code = p.topic_code
            """;

    private static final String COUNT_SELECT_SQL = "select count(*) from paper p join source s on s.id = p.source_id";

    private static final String LINK_SQL = """
            select id, coalesce(translated_title, title) as display_title, landing_url, hidden_at is not null as is_hidden
              from paper where id in (:paperIds)
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public AdminPaperOverview loadOverview(Instant todayStart, String reviewKindCode) {
        return namedParameterJdbcTemplate.queryForObject(OVERVIEW_SQL,
                Map.of("todayStart", Timestamp.from(todayStart), "reviewKindCode", reviewKindCode,
                        "pendingStatus", ReviewItemStatus.PENDING.name()),
                (resultSet, rowNumber) -> new AdminPaperOverview(resultSet.getLong("total_count"),
                        resultSet.getLong("pending_count"), resultSet.getLong("done_count"), resultSet.getLong("failed_count"),
                        resultSet.getLong("no_abstract_count"), resultSet.getLong("hidden_count"),
                        resultSet.getLong("collected_today_count"), resultSet.getLong("open_review_count")));
    }

    /** 조건 목록 1쪽 (최신 게시 먼저) */
    public List<AdminPaperRow> findRows(AdminPaperSearch search, int pageSize) {
        Map<String, Object> parameters = new HashMap<>();
        String whereClause = toWhereClause(search, parameters);
        parameters.put("limit", pageSize);
        parameters.put("offset", (search.pageNumber() - 1) * pageSize);
        return namedParameterJdbcTemplate.query(ROW_SELECT_SQL + whereClause
                + " order by p.published_at desc, p.id desc limit :limit offset :offset", parameters,
                (resultSet, rowNumber) -> toRow(resultSet));
    }

    public long countRows(AdminPaperSearch search) {
        Map<String, Object> parameters = new HashMap<>();
        Long count = namedParameterJdbcTemplate.queryForObject(COUNT_SELECT_SQL + toWhereClause(search, parameters),
                parameters, Long.class);
        return count == null ? 0 : count;
    }

    /** 출처 id > 논문 수 */
    public Map<Long, Long> countPapersBySourceId() {
        Map<Long, Long> paperCountBySourceId = new HashMap<>();
        namedParameterJdbcTemplate.query("select source_id, count(*) as paper_count from paper group by source_id",
                resultSet -> {
                    paperCountBySourceId.put(resultSet.getLong("source_id"), resultSet.getLong("paper_count"));
                });
        return paperCountBySourceId;
    }

    /** 분야 code > 논문 수 (분야 없는 논문은 뺌) */
    public Map<String, Long> countPapersByTopicCode() {
        Map<String, Long> paperCountByTopicCode = new HashMap<>();
        namedParameterJdbcTemplate.query("select topic_code, count(*) as paper_count from paper "
                + "where topic_code is not null group by topic_code", resultSet -> {
                    paperCountByTopicCode.put(resultSet.getString("topic_code"), resultSet.getLong("paper_count"));
                });
        return paperCountByTopicCode;
    }

    /** 논문 id > 링크 (없는 id 는 빠짐) */
    public Map<Long, AdminPaperLink> findLinksById(Collection<Long> paperIds) {
        Map<Long, AdminPaperLink> linkById = new HashMap<>();
        if (paperIds.isEmpty()) {
            return linkById;
        }
        namedParameterJdbcTemplate.query(LINK_SQL, Map.of("paperIds", paperIds), resultSet -> {
            long paperId = resultSet.getLong("id");
            linkById.put(paperId, new AdminPaperLink(paperId, resultSet.getString("display_title"),
                    resultSet.getString("landing_url"), resultSet.getBoolean("is_hidden")));
        });
        return linkById;
    }

    // 조건 > where 절 (값은 이름 있는 인자, 제목 검색은 like 특수문자 이스케이프)
    private static String toWhereClause(AdminPaperSearch search, Map<String, Object> parameters) {
        List<String> conditions = new ArrayList<>();
        if (search.summaryStatus() != null) {
            conditions.add("p.summary_status = :summaryStatus");
            parameters.put("summaryStatus", search.summaryStatus().name());
        }
        if (search.sourceCode() != null) {
            conditions.add("s.code = :sourceCode");
            parameters.put("sourceCode", search.sourceCode());
        }
        if (search.topicCode() != null) {
            conditions.add("p.topic_code = :topicCode");
            parameters.put("topicCode", search.topicCode());
        }
        if (search.isHiddenOnly()) {
            conditions.add("p.hidden_at is not null");
        }
        if (search.isVisibleOnly()) {
            conditions.add("p.hidden_at is null");
        }
        if (search.titleQuery() != null) {
            conditions.add("(p.title ilike :titlePattern or p.translated_title ilike :titlePattern)");
            parameters.put("titlePattern", "%" + escapeLikePattern(search.titleQuery()) + "%");
        }
        return conditions.isEmpty() ? "" : " where " + String.join(" and ", conditions);
    }

    private static String escapeLikePattern(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static AdminPaperRow toRow(ResultSet resultSet) throws SQLException {
        return new AdminPaperRow(resultSet.getLong("id"), resultSet.getString("display_title"), resultSet.getString("title"),
                resultSet.getString("source_code"), resultSet.getString("source_name"), resultSet.getString("venue_name"),
                resultSet.getString("topic_code"), resultSet.getString("topic_name"),
                PaperSummaryStatus.valueOf(resultSet.getString("summary_status")), resultSet.getInt("summary_attempt_count"),
                resultSet.getString("summary_failure_reason"), resultSet.getBoolean("is_hidden"),
                toInstant(resultSet.getTimestamp("published_at")), toInstant(resultSet.getTimestamp("collected_at")),
                resultSet.getString("landing_url"));
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
