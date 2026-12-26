package kr.suhsaechan.secbrief.application.notification;

import java.util.Map;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 알림 누름 기록 (#129): 알림함 기록의 누름 수 +1 > 있는 기록이면 일별 알림 누름 수 +1
 * 기기·사용자를 남기지 않음 (건수만), 없는 번호는 조용히 무시
 */
@Component
@RequiredArgsConstructor
public class NotificationOpenRecorder {

    // 엔티티를 읽지 않고 한 줄 더하기 (누름이 몰려도 짧게 끝남)
    private static final String INCREMENT_OPEN_COUNT_SQL =
            "update notification set open_count = open_count + 1"
                    + " where (id = :notificationId and push_device_id is null) or public_number = :notificationId";

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;
    private final ApiUsageCounter apiUsageCounter;

    /**
     * @return 있는 기록이면 true
     */
    public boolean recordOpen(long notificationId) {
        int updatedRowCount = namedParameterJdbcTemplate.update(INCREMENT_OPEN_COUNT_SQL,
                Map.of("notificationId", notificationId));
        if (updatedRowCount == 0) {
            return false;
        }
        apiUsageCounter.increment(ApiUsageGroup.NOTIFICATION_OPEN);
        return true;
    }
}
