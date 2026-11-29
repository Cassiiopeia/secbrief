package kr.suhsaechan.secbrief.application.admin.log;

/**
 * 파일 훑기 결과: 읽은 줄 수, 줄 수 상한에 닿아 멈췄는지, 받는 쪽이 그만 받겠다고 했는지
 */
public record LogScanResult(long scannedLineCount, boolean isScanLimitReached, boolean isStoppedByConsumer) {
}
