package kr.suhsaechan.secbrief.application.admin.story;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.story.StoryJoinSource;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchReason;
import kr.suhsaechan.secbrief.common.review.ReviewItemStatus;
import kr.suhsaechan.secbrief.advisory.story.StoryPairKey;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 묶음 화면 조회 (읽기만): 숫자 한 번에(대기 후보는 공통 검토 큐 STORY_PAIR), 최근 묶음 + 기사, 최근 자동 묶음 표본
 */
@Repository
@RequiredArgsConstructor
public class AdminStoryQueryRepository {

    private static final String SUMMARY_SQL = """
            select
                (select count(*) from article_story) as story_count,
                (select count(*) from article_story_member) as grouped_article_count,
                (select count(*) from article where kind = :newsKind and published_at >= :since) as recent_news_count,
                (select count(*) - count(distinct m.story_id) from article_story_member m
                   join article a on a.id = m.article_id
                  where a.kind = :newsKind and a.published_at >= :since) as recent_news_grouped_surplus,
                (select count(*) from review_item where kind_code = :pairKindCode and status = :pendingStatus) as pending_proposal_count,
                (select count(*) from article_story_member where joined_by = :autoJoinSource) as auto_joined_article_count,
                (select count(distinct split_article_id) from article_story_separation
                  where reason = 'SPLIT' and is_auto_joined_pair) as auto_joined_split_article_count
            """;

    // 최근 묶음 쪽 (마지막 게시일 최근 순)
    private static final String STORY_PAGE_SQL = """
            select id, is_lead_fixed, article_count, first_published_at, last_published_at
              from article_story order by last_published_at desc, id desc limit :limit offset :offset
            """;

    // 묶음 기사 (대표 먼저 > 게시 순)
    private static final String STORY_ARTICLE_SQL = """
            select m.story_id, a.id, coalesce(a.translated_title, a.title) as title, a.kind, a.publisher_name, a.published_at,
                   a.original_url, m.match_reason, m.match_score, m.joined_by, (s.lead_article_id = a.id) as is_lead
              from article_story_member m
              join article_story s on s.id = m.story_id
              join article a on a.id = m.article_id
             where m.story_id in (:storyIds)
             order by m.story_id, (s.lead_article_id = a.id) desc, a.published_at, a.id
            """;

    // 최근 자동 묶음 표본: 규칙이 붙인 기사 (첫 기사 제외) + 같은 묶음 대표
    private static final String AUTO_SAMPLE_STORY_ID_SQL = """
            select m.story_id from article_story_member m
             where m.joined_by = :autoJoinSource and m.match_reason <> :firstReason
             group by m.story_id order by max(m.joined_at) desc limit :limit
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public AdminStorySummary loadSummary(Instant since) {
        Map<String, Object> parameters = Map.of(
                "newsKind", ArticleKind.NEWS.name(),
                "since", toOffsetDateTime(since),
                "pairKindCode", StoryPairKey.REVIEW_KIND_CODE,
                "pendingStatus", ReviewItemStatus.PENDING.name(),
                "autoJoinSource", StoryJoinSource.AUTO.name());
        return namedParameterJdbcTemplate.queryForObject(SUMMARY_SQL, parameters,
                (resultSet, rowNumber) -> new AdminStorySummary(
                        resultSet.getLong("story_count"),
                        resultSet.getLong("grouped_article_count"),
                        resultSet.getLong("recent_news_count"),
                        resultSet.getLong("recent_news_grouped_surplus"),
                        resultSet.getLong("pending_proposal_count"),
                        resultSet.getLong("auto_joined_article_count"),
                        resultSet.getLong("auto_joined_split_article_count")));
    }

    /** 최근 묶음 쪽 (page 0 부터) */
    public List<AdminStoryRow> loadStories(int page, int pageSize) {
        List<StoryHeader> headers = namedParameterJdbcTemplate.query(STORY_PAGE_SQL,
                Map.of("limit", pageSize, "offset", page * pageSize),
                (resultSet, rowNumber) -> new StoryHeader(resultSet.getLong("id"), resultSet.getBoolean("is_lead_fixed"),
                        resultSet.getInt("article_count"), toInstant(resultSet.getTimestamp("first_published_at")),
                        toInstant(resultSet.getTimestamp("last_published_at"))));
        return toStoryRows(headers);
    }

    /** 최근 자동 묶음 표본 (묶음 단위) */
    public List<AdminStoryRow> loadRecentAutoStories(int limit) {
        List<Long> storyIds = namedParameterJdbcTemplate.queryForList(AUTO_SAMPLE_STORY_ID_SQL,
                Map.of("autoJoinSource", StoryJoinSource.AUTO.name(), "firstReason", StoryMatchReason.FIRST.name(),
                        "limit", limit), Long.class);
        if (storyIds.isEmpty()) {
            return List.of();
        }
        Map<Long, StoryHeader> headerById = new HashMap<>();
        namedParameterJdbcTemplate.query(
                "select id, is_lead_fixed, article_count, first_published_at, last_published_at from article_story where id in (:storyIds)",
                Map.of("storyIds", storyIds),
                resultSet -> {
                    headerById.put(resultSet.getLong("id"), new StoryHeader(resultSet.getLong("id"),
                            resultSet.getBoolean("is_lead_fixed"), resultSet.getInt("article_count"),
                            toInstant(resultSet.getTimestamp("first_published_at")),
                            toInstant(resultSet.getTimestamp("last_published_at"))));
                });
        return toStoryRows(storyIds.stream().map(headerById::get).filter(Objects::nonNull).toList());
    }

    private List<AdminStoryRow> toStoryRows(List<StoryHeader> headers) {
        if (headers.isEmpty()) {
            return List.of();
        }
        Map<Long, List<AdminStoryArticleRow>> articlesByStoryId = loadStoryArticles(
                headers.stream().map(StoryHeader::storyId).toList());
        List<AdminStoryRow> rows = new ArrayList<>();
        for (StoryHeader header : headers) {
            rows.add(new AdminStoryRow(header.storyId(), header.isLeadFixed(), header.articleCount(), header.firstPublishedAt(),
                    header.lastPublishedAt(), articlesByStoryId.getOrDefault(header.storyId(), List.of())));
        }
        return rows;
    }

    private Map<Long, List<AdminStoryArticleRow>> loadStoryArticles(Collection<Long> storyIds) {
        Map<Long, List<AdminStoryArticleRow>> articlesByStoryId = new LinkedHashMap<>();
        namedParameterJdbcTemplate.query(STORY_ARTICLE_SQL, Map.of("storyIds", storyIds), resultSet -> {
            articlesByStoryId.computeIfAbsent(resultSet.getLong("story_id"), storyId -> new ArrayList<>())
                    .add(new AdminStoryArticleRow(resultSet.getLong("id"), resultSet.getString("title"),
                            ArticleKind.valueOf(resultSet.getString("kind")), resultSet.getString("publisher_name"),
                            toInstant(resultSet.getTimestamp("published_at")), resultSet.getString("original_url"),
                            StoryMatchReason.valueOf(resultSet.getString("match_reason")), resultSet.getBigDecimal("match_score"),
                            StoryJoinSource.valueOf(resultSet.getString("joined_by")), resultSet.getBoolean("is_lead")));
        });
        return articlesByStoryId;
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    // timestamptz 비교 인자 (Instant 는 드라이버가 타입을 못 정함)
    private static OffsetDateTime toOffsetDateTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private record StoryHeader(long storyId, boolean isLeadFixed, int articleCount, Instant firstPublishedAt,
                               Instant lastPublishedAt) {
    }
}
