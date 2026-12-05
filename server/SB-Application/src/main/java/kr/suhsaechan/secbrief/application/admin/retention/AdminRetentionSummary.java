package kr.suhsaechan.secbrief.application.admin.retention;

/**
 * 리텐션 숫자 카드: 어제 앱 연 기기, 지난주 코호트 첫날 기기·D1 %, 최근 7일 좋아요, 최근 7일 알림 누름률 %
 * 비율은 분모가 0 이면 null (화면은 "-")
 */
public record AdminRetentionSummary(long yesterdayActiveDeviceCount, long lastWeekCohortDeviceCount,
                                    Integer lastWeekCohortDay1Percent, long recent7DaysLikeCount,
                                    Integer recent7DaysNotificationOpenPercent) {
}
