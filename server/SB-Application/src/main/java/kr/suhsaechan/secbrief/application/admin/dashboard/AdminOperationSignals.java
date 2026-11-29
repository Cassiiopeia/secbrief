package kr.suhsaechan.secbrief.application.admin.dashboard;

import java.util.List;

/**
 * 대시보드 확인할 일 신호 8개 (#129): 오늘 AI 예산 소진, 실패 중인 해외 지표, 경보단계 제목 못 읽음, 오늘 푸시 실패(발송 + 접수증),
 * 새 제보(#149), 최근 24시간 서버 ERROR 로그 수(#150), 원문 변경 추적 실패(#153, 마지막 실패 또는 6시간 넘게 성공 없음), 검토할 일 추천(#168, 대기 수는 함께 보여 줌)
 */
public record AdminOperationSignals(boolean isAiBudgetExhausted, List<String> failingIndicatorCodes,
                                    boolean isLatestAlertLevelUnparsed, long todayPushFailureCount,
                                    long newFeedbackCount, long recentServerErrorCount, boolean isSourceChangeTrackingFailing,
                                    long pendingReviewCount, long recommendedReviewCount) {

    public boolean hasFailingIndicator() {
        return !failingIndicatorCodes.isEmpty();
    }

    /** 신호가 하나라도 있는지 (확인할 일 카드 강조) */
    public boolean hasSignal() {
        return isAiBudgetExhausted || hasFailingIndicator() || isLatestAlertLevelUnparsed || todayPushFailureCount > 0
                || newFeedbackCount > 0 || recentServerErrorCount > 0 || isSourceChangeTrackingFailing
                || recommendedReviewCount > 0;
    }
}
