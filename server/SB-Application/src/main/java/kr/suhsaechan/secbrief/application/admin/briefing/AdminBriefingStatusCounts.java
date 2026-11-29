package kr.suhsaechan.secbrief.application.admin.briefing;

/**
 * 요약 상태별 기사 수 5개: 대기, 브리핑 완료, 이전 구조만(브리핑 없음), 실패(시도 3회), 입력 없음
 */
public record AdminBriefingStatusCounts(long pendingCount, long briefCount, long legacyOnlyCount, long failedCount,
                                        long noInputCount) {

    public long totalCount() {
        return pendingCount + briefCount + legacyOnlyCount + failedCount + noInputCount;
    }
}
