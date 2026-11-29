package kr.suhsaechan.secbrief.application.admin.briefing;

/**
 * 출처별 요약 상태 1행: 출처, 상태별 기사 수, 요약 입력을 다시 받는 출처인지 (아니면 입력 없음은 그대로 남음)
 */
public record AdminBriefingSourceRow(String sourceCode, String displayName, long briefCount, long legacyOnlyCount,
                                     long pendingCount, long failedCount, long noInputCount,
                                     boolean isSourceTextRefetchSupported) {
}
