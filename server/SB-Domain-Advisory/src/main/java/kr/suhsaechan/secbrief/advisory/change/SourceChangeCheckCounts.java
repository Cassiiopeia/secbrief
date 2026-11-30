package kr.suhsaechan.secbrief.advisory.change;

/**
 * 변경 추적 실행 1번의 건수 6개: 읽은 수, 바뀐 기사(화면 변경), 새 기사, 철회, 다시 요약 요청, 사실 값만 바뀌어 건너뜀
 */
public record SourceChangeCheckCounts(int readCount, int changedArticleCount, int createdArticleCount,
                                      int withdrawnCount, int refreshRequestedCount, int refreshSkippedCount) {

    public static final SourceChangeCheckCounts EMPTY = new SourceChangeCheckCounts(0, 0, 0, 0, 0, 0);
}
