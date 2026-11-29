package kr.suhsaechan.secbrief.application.admin.classification;

/**
 * 주제별 건수 1행: code·이름(카탈로그에 없으면 code), 보이는지, 전체·최근 30일·뉴스 건수
 */
public record AdminTopicCountRow(String code, String name, boolean isVisible, long totalCount, long recentCount,
                                 long newsCount) {
}
