package kr.suhsaechan.secbrief.application.admin.interest;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.application.admin.label.AdminDisplayLabels;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 관심 기술·분류 화면 조회: 기기 수, 항목별 구독 기기 수, 분야 분포, 분류 근거별 수, 다시 분류 실행 기록
 */
@Repository
@RequiredArgsConstructor
public class AdminInterestQueryRepository {

    // 분류 안 한 글(경보단계·보고서)의 분야 칸 표시값
    static final String UNCLASSIFIED_FIELD_CODE = "-";
    private static final String DEVICE_COUNT_SQL = """
            select (select count(*) from push_device) as device_count,
                   (select count(distinct push_device_id) from push_device_interest) as interest_device_count
            """;
    // 카탈로그에서 지운·없는 code 도 보이게 왼쪽은 구독 표
    private static final String SUBSCRIPTION_SQL = """
            select i.kind, i.code, coalesce(t.name, i.code) as name, coalesce(t.is_visible, false) as is_visible,
                   count(*) as device_count
              from push_device_interest i
              left join catalog_tag t on t.kind = i.kind and t.code = i.code
             group by i.kind, i.code, t.name, t.is_visible
             order by device_count desc, i.kind, i.code
             limit :limit
            """;
    // 분야 분포·분류 근거: 뉴스는 기술 분야를 쓰지 않아 뺌 (대부분 그 밖이라 비율이 부풀려짐, #160)
    private static final String FIELD_DISTRIBUTION_SQL = """
            select coalesce(a.field_code, :unclassifiedFieldCode) as field_code,
                   coalesce(t.name, '분류하지 않는 글 (경보단계·보고서 등)') as field_name, count(*) as article_count
              from article a
              left join catalog_tag t on t.kind = 'FIELD' and t.code = a.field_code
             where a.classified_at is not null and a.collected_at >= :since and a.kind <> :newsKind
             group by a.field_code, t.name, t.display_order
             order by article_count desc, t.display_order
            """;
    private static final String CLASSIFICATION_SOURCE_SQL = """
            select count(*) filter (where field_source = 'PRODUCT' and collected_at >= :since and kind <> :newsKind) as product_count,
                   count(*) filter (where field_source = 'KEYWORD' and collected_at >= :since and kind <> :newsKind) as keyword_count,
                   count(*) filter (where field_source = 'AI' and collected_at >= :since and kind <> :newsKind) as ai_count,
                   count(*) filter (where field_source = 'NONE' and collected_at >= :since and kind <> :newsKind) as none_count,
                   count(*) filter (where classified_at is null) as unclassified_count
              from article
            """;
    private static final String RECLASSIFY_RUN_SQL = """
            select created_at, admin_username, detail
              from admin_audit_log
             where action = :action
             order by created_at desc
             limit :limit
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public AdminInterestDeviceCounts countDevices() {
        return namedParameterJdbcTemplate.queryForObject(DEVICE_COUNT_SQL, Map.of(), (resultSet, rowNumber) ->
                new AdminInterestDeviceCounts(resultSet.getLong("device_count"), resultSet.getLong("interest_device_count")));
    }

    public List<AdminInterestSubscriptionRow> findSubscriptions(int limit) {
        return namedParameterJdbcTemplate.query(SUBSCRIPTION_SQL, Map.of("limit", limit), (resultSet, rowNumber) -> {
            CatalogTagKind kind = CatalogTagKind.valueOf(resultSet.getString("kind"));
            return new AdminInterestSubscriptionRow(kind, AdminDisplayLabels.ofCatalogTagKind(kind),
                        resultSet.getString("code"), resultSet.getString("name"), resultSet.getBoolean("is_visible"),
                        resultSet.getLong("device_count"));
        });
    }

    /**
     * 분야별 기사 수 (비율은 서비스가 계산, 여기서는 0)
     */
    public List<AdminClassificationRow> countByField(Instant since) {
        return namedParameterJdbcTemplate.query(FIELD_DISTRIBUTION_SQL,
                Map.of("since", since.atZone(SeoulCalendar.SEOUL).toOffsetDateTime(),
                        "unclassifiedFieldCode", UNCLASSIFIED_FIELD_CODE, "newsKind", ArticleKind.NEWS.name()),
                (resultSet, rowNumber) -> new AdminClassificationRow(resultSet.getString("field_code"),
                        resultSet.getString("field_name"), resultSet.getLong("article_count"), 0));
    }

    public AdminClassificationSourceCounts countByClassificationSource(Instant since) {
        return namedParameterJdbcTemplate.queryForObject(CLASSIFICATION_SOURCE_SQL,
                Map.of("since", since.atZone(SeoulCalendar.SEOUL).toOffsetDateTime(), "newsKind", ArticleKind.NEWS.name()),
                (resultSet, rowNumber) -> new AdminClassificationSourceCounts(resultSet.getLong("product_count"),
                        resultSet.getLong("keyword_count"), resultSet.getLong("ai_count"), resultSet.getLong("none_count"),
                        resultSet.getLong("unclassified_count")));
    }

    public List<AdminReclassifyRunRow> findReclassifyRuns(int limit) {
        return namedParameterJdbcTemplate.query(RECLASSIFY_RUN_SQL,
                Map.of("action", AdminAuditAction.CATALOG_RECLASSIFY.name(), "limit", limit),
                (resultSet, rowNumber) -> new AdminReclassifyRunRow(resultSet.getTimestamp("created_at").toInstant(),
                        resultSet.getString("admin_username"), resultSet.getString("detail")));
    }
}
