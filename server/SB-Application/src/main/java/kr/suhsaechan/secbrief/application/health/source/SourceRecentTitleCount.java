package kr.suhsaechan.secbrief.application.health.source;

/**
 * 출처 1곳 최근 6시간 수집 글 수, 그중 같은 출처 30일 안 이전 글과 제목이 같은 글 수 (중복 판정 실패 신호)
 */
public record SourceRecentTitleCount(int collectedCount, int duplicateTitleCount) {

    public static final SourceRecentTitleCount EMPTY = new SourceRecentTitleCount(0, 0);
}
