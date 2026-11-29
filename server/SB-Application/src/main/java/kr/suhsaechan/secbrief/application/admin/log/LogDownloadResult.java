package kr.suhsaechan.secbrief.application.admin.log;

/**
 * 내려받기 결과: 쓴 항목 수, 항목 상한으로 잘렸는지, 기간을 줄였는지 (관리자 기록 내용에 씀)
 */
public record LogDownloadResult(int writtenEntryCount, boolean isTruncated, boolean isRangeClamped) {
}
