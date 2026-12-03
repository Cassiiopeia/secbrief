package kr.suhsaechan.secbrief.advisory.summary;

/**
 * 요약 대기 사유 (앱 상세 summaryPendingReason, #252): 순서대로 쉬고 있는 까닭
 * 사유가 없으면 곧 요약할 기사 (응답 null)
 */
public enum SummaryPendingReason {
    // 오늘(서울 날짜) 요약 호출 상한에 닿았거나, 남겨 둔 몫이라 먼저 할 기사만 요약 중
    DAILY_LIMIT,
    // AI 예산(하루·이번 달 추정 비용 상한)을 다 씀
    AI_BUDGET
}
