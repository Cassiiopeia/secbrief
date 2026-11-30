package kr.suhsaechan.secbrief.application.admin.classification;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleTopicCode;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 분류 현황 조회 (읽기만): 기사 숫자 한 번에, 주제별 건수 (후보 목록은 공통 검토 큐)
 */
@Repository
@RequiredArgsConstructor
public class AdminClassificationQueryRepository {

    // 후보 대기·추천 수는 공통 검토 큐 (ReviewQueueQueryService)
    private static final String SUMMARY_SQL = """
            select
                (select count(*) from article) as total_count,
                (select count(*) from article where kind = :newsKind) as news_count,
                (select count(*) from article where kind = :newsKind and topic = :generalTopic) as news_general_topic_count,
                (select count(*) from article where kind <> :newsKind and classified_at is not null and field_code is not null
                    and product_code is null and subject_name is not null) as subject_without_product_count,
                (select count(*) from article where classified_at is null) as unclassified_count
            """;

    private static final String TOPIC_COUNT_SQL = """
            select topic, count(*) as total_count,
                   count(*) filter (where published_at >= :since) as recent_count,
                   count(*) filter (where kind = :newsKind) as news_count
              from article group by topic
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    /** 기사 숫자 (후보 대기·추천 수는 부르는 쪽이 채움) */
    public AdminClassificationSummary loadSummary(long pendingProposalCount, long highlightedProposalCount) {
        Map<String, Object> parameters = Map.of(
                "newsKind", ArticleKind.NEWS.name(),
                "generalTopic", ArticleTopicCode.GENERAL);
        return namedParameterJdbcTemplate.queryForObject(SUMMARY_SQL, parameters,
                (resultSet, rowNumber) -> new AdminClassificationSummary(
                        resultSet.getLong("total_count"),
                        resultSet.getLong("news_count"),
                        resultSet.getLong("news_general_topic_count"),
                        resultSet.getLong("subject_without_product_count"),
                        resultSet.getLong("unclassified_count"),
                        pendingProposalCount,
                        highlightedProposalCount));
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

    // timestamptz 비교 인자 (Instant 는 드라이버가 타입을 못 정함)
    private static OffsetDateTime toOffsetDateTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
