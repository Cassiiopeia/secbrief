package kr.suhsaechan.secbrief.application.admin.classification;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.catalog.proposal.CatalogProposalSource;
import kr.suhsaechan.secbrief.advisory.catalog.proposal.CatalogProposalStatus;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleTopicCode;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.constant.ClassificationSource;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 분류 현황 조회 (읽기만): 숫자 한 번에, 주제별·분야별 건수, 후보 목록(대기·처리됨) + 근거 기사 수·예시 제목
 */
@Repository
@RequiredArgsConstructor
public class AdminClassificationQueryRepository {

    // 후보 예시 제목 수 (최근 게시 순)
    private static final int SAMPLE_TITLE_COUNT = 3;
    private static final String SAMPLE_TITLE_DELIMITER = "\n";

    private static final String SUMMARY_SQL = """
            select
                (select count(*) from article) as total_count,
                (select count(*) from article where kind = :newsKind) as news_count,
                (select count(*) from article where kind = :newsKind and topic = :generalTopic) as news_general_topic_count,
                (select count(*) from article where kind <> :newsKind and field_code is not null) as field_classified_count,
                (select count(*) from article where kind <> :newsKind and field_code = :otherFieldCode) as unknown_field_count,
                (select count(*) from article where kind <> :newsKind and classified_at is not null and field_code is not null
                    and product_code is null and subject_name is not null) as subject_without_product_count,
                (select count(*) from article where classified_at is null) as unclassified_count,
                (select count(*) from catalog_proposal where status = :pendingStatus) as pending_proposal_count,
                (select count(*) from (select p.id from catalog_proposal p
                    join catalog_proposal_article pa on pa.proposal_id = p.id
                    where p.status = :pendingStatus group by p.id having count(*) >= :highlightCount) highlighted)
                    as highlighted_proposal_count
            """;

    private static final String TOPIC_COUNT_SQL = """
            select topic, count(*) as total_count,
                   count(*) filter (where published_at >= :since) as recent_count,
                   count(*) filter (where kind = :newsKind) as news_count
              from article group by topic
            """;

    private static final String FIELD_COUNT_SQL = """
            select field_code, field_source, count(*) as article_count
              from article where kind <> :newsKind and field_code is not null
             group by field_code, field_source
            """;

    // 상태별 후보: 근거 기사 많은 순 > 최근 본 순 (대기), 처리 때 최근 순 (처리됨)
    private static final String PROPOSAL_SQL = """
            select p.id, p.kind, p.display_name, p.source, p.status, p.resolved_code, p.first_seen_at, p.last_seen_at,
                   p.resolved_at, count(pa.article_id) as article_count,
                   (select string_agg(sample.title, :sampleDelimiter) from (
                        select coalesce(a.translated_title, a.title) as title from catalog_proposal_article x
                          join article a on a.id = x.article_id
                         where x.proposal_id = p.id order by a.published_at desc limit :sampleCount) sample) as sample_titles
              from catalog_proposal p
              left join catalog_proposal_article pa on pa.proposal_id = p.id
             where p.status in (:statuses) and (cast(:kind as varchar) is null or p.kind = cast(:kind as varchar))
             group by p.id
             order by %s
             limit :limit
            """;
    private static final String PENDING_ORDER = "count(pa.article_id) desc, p.last_seen_at desc, p.id desc";
    private static final String RESOLVED_ORDER = "p.resolved_at desc nulls last, p.id desc";

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public AdminClassificationSummary loadSummary() {
        Map<String, Object> parameters = Map.of(
                "newsKind", ArticleKind.NEWS.name(),
                "generalTopic", ArticleTopicCode.GENERAL,
                "otherFieldCode", TagCatalog.OTHER_CODE,
                "pendingStatus", CatalogProposalStatus.PENDING.name(),
                "highlightCount", AdminProposalRow.HIGHLIGHT_ARTICLE_COUNT);
        return namedParameterJdbcTemplate.queryForObject(SUMMARY_SQL, parameters,
                (resultSet, rowNumber) -> new AdminClassificationSummary(
                        resultSet.getLong("total_count"),
                        resultSet.getLong("news_count"),
                        resultSet.getLong("news_general_topic_count"),
                        resultSet.getLong("field_classified_count"),
                        resultSet.getLong("unknown_field_count"),
                        resultSet.getLong("subject_without_product_count"),
                        resultSet.getLong("unclassified_count"),
                        resultSet.getLong("pending_proposal_count"),
                        resultSet.getLong("highlighted_proposal_count")));
    }

    /** 주제 code > 건수 3개 [전체, since 이후, 뉴스] */
    public Map<String, long[]> loadTopicCounts(Instant since) {
        Map<String, long[]> countsByTopic = new HashMap<>();
        namedParameterJdbcTemplate.query(TOPIC_COUNT_SQL,
                Map.of("since", toOffsetDateTime(since), "newsKind", ArticleKind.NEWS.name()),
                resultSet -> {
                    countsByTopic.put(resultSet.getString("topic"), new long[]{resultSet.getLong("total_count"),
                            resultSet.getLong("recent_count"), resultSet.getLong("news_count")});
                });
        return countsByTopic;
    }

    /** 분야 code > 근거 > 건수 */
    public Map<String, Map<ClassificationSource, Long>> loadFieldCounts() {
        Map<String, Map<ClassificationSource, Long>> countsByField = new HashMap<>();
        namedParameterJdbcTemplate.query(FIELD_COUNT_SQL, Map.of("newsKind", ArticleKind.NEWS.name()), resultSet -> {
            String fieldSource = resultSet.getString("field_source");
            ClassificationSource classificationSource = fieldSource == null
                    ? ClassificationSource.NONE : ClassificationSource.valueOf(fieldSource);
            countsByField.computeIfAbsent(resultSet.getString("field_code"), code -> new HashMap<>())
                    .merge(classificationSource, resultSet.getLong("article_count"), Long::sum);
        });
        return countsByField;
    }

    /** 대기 후보 (종류 null 이면 전체) */
    public List<AdminProposalRow> loadPendingProposals(CatalogTagKind kind, int limit) {
        return loadProposals(List.of(CatalogProposalStatus.PENDING), kind, PENDING_ORDER, limit);
    }

    /** 처리한 후보 (승인·합침·무시, 최근 처리 순) */
    public List<AdminProposalRow> loadResolvedProposals(int limit) {
        return loadProposals(List.of(CatalogProposalStatus.APPROVED, CatalogProposalStatus.MERGED,
                CatalogProposalStatus.IGNORED), null, RESOLVED_ORDER, limit);
    }

    private List<AdminProposalRow> loadProposals(List<CatalogProposalStatus> statuses, CatalogTagKind kind,
                                                 String orderClause, int limit) {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("statuses", statuses.stream().map(Enum::name).toList());
        parameters.put("kind", kind == null ? null : kind.name());
        parameters.put("sampleDelimiter", SAMPLE_TITLE_DELIMITER);
        parameters.put("sampleCount", SAMPLE_TITLE_COUNT);
        parameters.put("limit", limit);
        return namedParameterJdbcTemplate.query(PROPOSAL_SQL.formatted(orderClause), parameters,
                (resultSet, rowNumber) -> toProposalRow(resultSet));
    }

    private static AdminProposalRow toProposalRow(ResultSet resultSet) throws SQLException {
        CatalogTagKind kind = CatalogTagKind.valueOf(resultSet.getString("kind"));
        String displayName = resultSet.getString("display_name");
        String sampleTitles = resultSet.getString("sample_titles");
        return new AdminProposalRow(resultSet.getLong("id"), kind, displayName,
                CatalogProposalSource.valueOf(resultSet.getString("source")),
                CatalogProposalStatus.valueOf(resultSet.getString("status")),
                resultSet.getString("resolved_code"), resultSet.getLong("article_count"),
                sampleTitles == null ? List.of() : Arrays.asList(sampleTitles.split(SAMPLE_TITLE_DELIMITER)),
                toInstant(resultSet.getTimestamp("first_seen_at")), toInstant(resultSet.getTimestamp("last_seen_at")),
                toInstant(resultSet.getTimestamp("resolved_at")),
                AdminClassificationService.toSuggestedCode(kind, displayName));
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    // timestamptz 비교 인자 (Instant 는 드라이버가 타입을 못 정함)
    private static OffsetDateTime toOffsetDateTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
