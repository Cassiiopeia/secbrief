package kr.suhsaechan.secbrief.application.notification.feedback;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 알림 피드백 저장·조회 (#165): 사유 목록, 대상 기록, 기기별 1행 저장(다시 누르면 바꿈), 관리자 건수
 * 기기는 push_device 번호만 (토큰·IP 없음)
 */
@Repository
@RequiredArgsConstructor
public class NotificationFeedbackRepository {

    private static final String ENABLED_REASONS_SQL = """
            select code, label, is_mismatch_signal from notification_feedback_reason
             where is_enabled order by display_order, code
            """;
    private static final String TARGET_KIND_SQL = 
            "select id, kind from notification"
                    + " where (id = :notificationId and push_device_id is null) or public_number = :notificationId";
    private static final String TARGET_ARTICLES_SQL = """
            select article_id, alert_category from notification_article
             where notification_id = :notificationId order by position
            """;
    private static final String STORED_FEEDBACK_SQL = """
            select f.kind, f.reason_code, coalesce(r.is_mismatch_signal, false) as is_mismatch_signal
              from notification_feedback f
              left join notification_feedback_reason r on r.code = f.reason_code
             where f.notification_id = :notificationId and f.push_device_id = :pushDeviceId
            """;
    // 기기별 1행: 같은 기기가 다시 누르면 종류·사유를 바꿈
    private static final String UPSERT_DEVICE_FEEDBACK_SQL = """
            insert into notification_feedback (notification_id, push_device_id, kind, reason_code, created_at, updated_at)
            values (:notificationId, :pushDeviceId, :kind, :reasonCode, :now, :now)
            on conflict (notification_id, push_device_id)
            do update set kind = excluded.kind, reason_code = excluded.reason_code, updated_at = excluded.updated_at
            """;
    private static final String INSERT_ANONYMOUS_FEEDBACK_SQL = """
            insert into notification_feedback (notification_id, kind, reason_code, created_at, updated_at)
            values (:notificationId, :kind, :reasonCode, :now, :now)
            """;
    // 종류·사유별 건수 (도움됐어요 먼저 > 사유 순서)
    private static final String COUNT_SELECT_SQL = """
            select f.kind, r.label, count(*) as feedback_count
              from notification_feedback f
              left join notification_feedback_reason r on r.code = f.reason_code
            """;
    private static final String COUNT_GROUP_SQL = """
             group by f.kind, r.label, r.display_order
             order by case f.kind when 'HELPFUL' then 0 else 1 end, r.display_order
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public List<NotificationFeedbackReason> findEnabledReasons() {
        return namedParameterJdbcTemplate.query(ENABLED_REASONS_SQL, Map.of(),
                (resultSet, rowNumber) -> new NotificationFeedbackReason(resultSet.getString("code"),
                        resultSet.getString("label"), resultSet.getBoolean("is_mismatch_signal")));
    }

    /** 앱이 보낸 번호 > 대상 (없는 기록이면 빈 값) */
    public Optional<NotificationFeedbackTarget> findTarget(long exposedNumber) {
        List<Map<String, Object>> rows = namedParameterJdbcTemplate.queryForList(TARGET_KIND_SQL,
                Map.of("notificationId", exposedNumber));
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        long notificationId = ((Number) rows.get(0).get("id")).longValue();
        List<NotificationFeedbackTarget.NotifiedArticle> notifiedArticles = namedParameterJdbcTemplate.query(
                TARGET_ARTICLES_SQL, Map.of("notificationId", notificationId),
                (resultSet, rowNumber) -> new NotificationFeedbackTarget.NotifiedArticle(
                        resultSet.getLong("article_id"), AlertCategory.valueOf(resultSet.getString("alert_category"))));
        return Optional.of(new NotificationFeedbackTarget(notificationId,
                NotificationKind.valueOf((String) rows.get(0).get("kind")), notifiedArticles));
    }

    public Optional<StoredNotificationFeedback> findStoredFeedback(long notificationId, long pushDeviceId) {
        return namedParameterJdbcTemplate.query(STORED_FEEDBACK_SQL,
                Map.of("notificationId", notificationId, "pushDeviceId", pushDeviceId),
                (resultSet, rowNumber) -> new StoredNotificationFeedback(
                        NotificationFeedbackKind.valueOf(resultSet.getString("kind")), resultSet.getString("reason_code"),
                        resultSet.getBoolean("is_mismatch_signal"))).stream().findFirst();
    }

    /** 저장 (기기가 없으면 매번 새 행) */
    public void save(long notificationId, Long pushDeviceId, NotificationFeedbackKind kind, String reasonCode, Instant now) {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("notificationId", notificationId);
        parameters.put("pushDeviceId", pushDeviceId);
        parameters.put("kind", kind.name());
        parameters.put("reasonCode", reasonCode);
        parameters.put("now", now.atOffset(ZoneOffset.UTC));
        namedParameterJdbcTemplate.update(pushDeviceId == null ? INSERT_ANONYMOUS_FEEDBACK_SQL : UPSERT_DEVICE_FEEDBACK_SQL,
                parameters);
    }

    /** 기록 1건의 종류·사유별 건수 */
    public List<NotificationFeedbackCountRow> countByNotification(long notificationId) {
        return namedParameterJdbcTemplate.query(COUNT_SELECT_SQL + " where f.notification_id = :notificationId" + COUNT_GROUP_SQL,
                Map.of("notificationId", notificationId), (resultSet, rowNumber) -> toCountRow(resultSet));
    }

    /** 기간 안 종류·사유별 건수 (관리자 알림 기록 화면) */
    public List<NotificationFeedbackCountRow> countSince(Instant since) {
        return namedParameterJdbcTemplate.query(COUNT_SELECT_SQL + " where f.updated_at >= :since" + COUNT_GROUP_SQL,
                Map.of("since", since.atOffset(ZoneOffset.UTC)), (resultSet, rowNumber) -> toCountRow(resultSet));
    }

    private static NotificationFeedbackCountRow toCountRow(ResultSet resultSet) throws SQLException {
        return new NotificationFeedbackCountRow(NotificationFeedbackKind.valueOf(resultSet.getString("kind")),
                resultSet.getString("label"), resultSet.getLong("feedback_count"));
    }
}
