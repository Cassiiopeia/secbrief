package kr.suhsaechan.secbrief.application.admin.interest;

/**
 * 분류 결과 1행 (최근 30일 수집, 분류한 기사): 분야 코드, 이름, 기사 수, 비율(%)
 */
public record AdminClassificationRow(String fieldCode, String fieldName, long articleCount, long ratePercent) {
}
