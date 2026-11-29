package kr.suhsaechan.secbrief.advisory.catalog;

/**
 * 주제의 바꿀 수 있는 값 (관리자 화면 입력): 이름, 짧은 이름, AI 설명, 별칭, 순서
 */
public record CatalogTopicContent(String name, String shortName, String aiDescription, String matchTerms,
                                  int displayOrder) {
}
