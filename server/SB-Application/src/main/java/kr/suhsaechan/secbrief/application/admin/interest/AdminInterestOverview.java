package kr.suhsaechan.secbrief.application.admin.interest;

import java.util.List;

/**
 * 관심 기술·분류 화면 묶음: 알림 켠 기기·관심 기술 고른 기기, 구독 순위, 분야 분포·"그 밖" 비율, 분류 근거, 다시 분류 기록
 */
public record AdminInterestOverview(AdminInterestDeviceCounts deviceCounts,
                                    List<AdminInterestSubscriptionRow> subscriptionRows,
                                    List<AdminClassificationRow> classificationRows, long otherFieldRatePercent,
                                    AdminClassificationSourceCounts classificationSourceCounts,
                                    List<AdminReclassifyRunRow> reclassifyRunRows) {
}
