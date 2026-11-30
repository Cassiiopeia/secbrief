package kr.suhsaechan.secbrief.application.admin.notification;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.AlertDeliveryMode;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 관리자 알림 기록 조회 (공지 제외): 탭별 목록·건수, 기록 1건과 묶인 기사, 최근 7일 기록·누름 수, 기기·대기 숫자
 */
@Repository
@RequiredArgsConstructor
public class AdminNotificationQueryRepository {

    // 목록·상세 공통 칸: 받은 기기 수 4개(#148), 묶인 기사 수, 지금 보류 중인 기기 수
    private static final String ROW_COLUMNS = """
            select n.id, n.alert_category, n.title, n.body, n.open_count, n.push_device_id, n.created_at, n.pushed_at,
                   n.target_device_count, n.accepted_device_count, n.failed_device_count, n.unregistered_device_count,
                   (select count(*) from notification_article na where na.notification_id = n.id) as article_count,
                   (select count(*) from push_device_held_push h where h.notification_id = n.id) as held_device_count
              from notification n
            """;
    private static final String ARTICLE_SQL = """
            select na.position, a.id, coalesce(a.translated_title, a.title) as title, s.display_name, na.alert_category
              from notification_article na
              join article a on a.id = na.article_id
              join source s on s.id = a.source_id
             where na.notification_id = :notificationId
             order by na.position
            """;
    private static final String RECORD_STATS_SQL = """
            select count(*) filter (where kind = 'ALERT' and push_device_id is null) as common_alert_count,
                   count(*) filter (where kind = 'ALERT' and push_device_id is not null) as device_alert_count,
                   count(*) filter (where kind = 'DIGEST') as digest_count,
                   coalesce(sum(open_count), 0) as open_count
              from notification
             where kind in ('ALERT', 'DIGEST') and created_at >= :since
            """;
    private static final String DEVICE_STATS_SQL = """
            select (select count(*) from push_device) as device_count,
                   (select count(*) from push_device where is_quiet_hours_enabled) as quiet_hours_device_count,
                   (select count(*) from push_device where alert_delivery_mode = :digestMode) as digest_device_count,
                   (select count(distinct push_device_id) from push_device_interest) as interest_device_count,
                   (select count(*) from push_device_held_push) as held_push_count,
                   (select count(*) from push_device_digest_item) as pending_digest_item_count,
                   (select count(*) from push_ticket) as pending_receipt_ticket_count
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public List<AdminNotificationRow> findRows(AdminNotificationScope scope, int limit, long offset) {
        return namedParameterJdbcTemplate.query(
                ROW_COLUMNS + " where " + scope.getWhereClause() + " order by n.id desc limit :limit offset :offset",
                Map.of("limit", limit, "offset", offset), (resultSet, rowNumber) -> toRow(resultSet));
    }

    public long countRows(AdminNotificationScope scope) {
        return namedParameterJdbcTemplate.queryForObject(
                "select count(*) from notification where " + scope.getWhereClause(), Map.of(), Long.class);
    }

    /**
     * 기록 1건 (공지는 빈 값: 공지 화면에서 봄)
     */
    public Optional<AdminNotificationRow> findRow(long notificationId) {
        return namedParameterJdbcTemplate.query(ROW_COLUMNS + " where n.id = :notificationId and n.kind <> 'NOTICE'",
                Map.of("notificationId", notificationId), (resultSet, rowNumber) -> toRow(resultSet)).stream().findFirst();
    }

    public List<AdminNotificationArticleRow> findArticles(long notificationId) {
        return namedParameterJdbcTemplate.query(ARTICLE_SQL, Map.of("notificationId", notificationId),
                (resultSet, rowNumber) -> new AdminNotificationArticleRow(resultSet.getInt("position") + 1,
                        resultSet.getLong("id"), resultSet.getString("title"), resultSet.getString("display_name"),
                        AlertCategory.valueOf(resultSet.getString("alert_category"))));
    }

    public AdminNotificationRecordStats countRecords(Instant since) {
        return namedParameterJdbcTemplate.queryForObject(RECORD_STATS_SQL,
                Map.of("since", since.atZone(SeoulCalendar.SEOUL).toOffsetDateTime()),
                (resultSet, rowNumber) -> new AdminNotificationRecordStats(resultSet.getLong("common_alert_count"),
                        resultSet.getLong("device_alert_count"), resultSet.getLong("digest_count"),
                        resultSet.getLong("open_count")));
    }

    public AdminNotificationDeviceStats countDevices() {
        return namedParameterJdbcTemplate.queryForObject(DEVICE_STATS_SQL,
                Map.of("digestMode", AlertDeliveryMode.DIGEST.name()),
                (resultSet, rowNumber) -> new AdminNotificationDeviceStats(resultSet.getLong("device_count"),
                        resultSet.getLong("quiet_hours_device_count"), resultSet.getLong("digest_device_count"),
                        resultSet.getLong("interest_device_count"), resultSet.getLong("held_push_count"),
                        resultSet.getLong("pending_digest_item_count"), resultSet.getLong("pending_receipt_ticket_count")));
    }

    private static AdminNotificationRow toRow(ResultSet resultSet) throws SQLException {
        String alertCategory = resultSet.getString("alert_category");
        return new AdminNotificationRow(resultSet.getLong("id"),
                alertCategory == null ? null : AlertCategory.valueOf(alertCategory),
                resultSet.getString("title"), resultSet.getString("body"), resultSet.getLong("article_count"),
                resultSet.getLong("held_device_count"), resultSet.getLong("open_count"),
                new AdminNotificationDeliveryCounts(resultSet.getInt("target_device_count"),
                        resultSet.getInt("accepted_device_count"), resultSet.getInt("failed_device_count"),
                        resultSet.getInt("unregistered_device_count")),
                resultSet.getObject("push_device_id") != null,
                toInstant(resultSet.getTimestamp("created_at")), toInstant(resultSet.getTimestamp("pushed_at")));
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
