package kr.suhsaechan.secbrief.application.admin.briefing;

import java.time.Instant;

/**
 * 요약 실패 기사 1행: 기사, 출처, 시도 횟수, 마지막 실패 사유(이 기록 이전 실패는 null), 수집 시각, 다시 요약 가능 여부
 */
public record AdminBriefingFailureRow(long articleId, String title, String sourceName, int attemptCount,
                                      String failureReason, Instant collectedAt, boolean canResummarize) {
}
