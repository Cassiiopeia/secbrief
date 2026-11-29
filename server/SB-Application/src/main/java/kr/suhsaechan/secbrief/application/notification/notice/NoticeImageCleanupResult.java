package kr.suhsaechan.secbrief.application.notification.notice;

/**
 * 지울 이미지 정리 결과: 지운 수, 남은 수(실패·저장소 미설정)
 */
public record NoticeImageCleanupResult(int deletedCount, int remainingCount) {
}
