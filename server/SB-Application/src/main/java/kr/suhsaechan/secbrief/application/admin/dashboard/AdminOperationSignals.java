package kr.suhsaechan.secbrief.application.admin.dashboard;

import java.util.List;

/**
 * 대시보드 확인할 일 신호 5개 (#129, #150): 오늘 AI 예산 소진, 실패 중인 해외 지표, 경보단계 제목 못 읽음,
 * 오늘 푸시 실패(발송 + 접수증), 최근 24시간 서버 ERROR 로그 수
 */
public record AdminOperationSignals(boolean isAiBudgetExhausted, List<String> failingIndicatorCodes,
                                    boolean isLatestAlertLevelUnparsed, long todayPushFailureCount,
                                    long recentServerErrorCount) {

    public boolean hasFailingIndicator() {
        return !failingIndicatorCodes.isEmpty();
    }

    /** 신호가 하나라도 있는지 (확인할 일 카드 강조) */
    public boolean hasSignal() {
        return isAiBudgetExhausted || hasFailingIndicator() || isLatestAlertLevelUnparsed || todayPushFailureCount > 0
                || recentServerErrorCount > 0;
    }
}
