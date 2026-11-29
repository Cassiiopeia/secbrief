package kr.suhsaechan.secbrief.application.admin.briefing;

/**
 * 최근 7일 요약 호출: 작성 호출 수, 고쳐 쓰기 호출 수 (ai_call_log SUMMARY·SUMMARY_REPAIR, 성공·실패 모두)
 */
public record AdminBriefingCallStats(long summaryCallCount, long repairCallCount) {

    /** 고쳐 쓰기 비율 (%, 작성 호출이 없으면 0): 검증에 걸려 다시 쓴 초안 비율 */
    public long repairRatePercent() {
        return summaryCallCount == 0 ? 0 : Math.round(repairCallCount * 100.0 / summaryCallCount);
    }
}
