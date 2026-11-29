package kr.suhsaechan.secbrief.application.admin.classification;

/**
 * 분야별 건수 1행 (뉴스 밖): code·이름, 전체, 근거별 건수 4개 (제품·낱말·AI·없음)
 */
public record AdminFieldCountRow(String code, String name, long totalCount, long productSourceCount,
                                 long keywordSourceCount, long aiSourceCount, long noneSourceCount) {
}
