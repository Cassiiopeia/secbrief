package kr.suhsaechan.secbrief.advisory.ai;

/**
 * AI 가 고를 수 있는 분류 항목 1개 (카탈로그 TOPIC·FIELD): code + 설명 + 예시 낱말 (없으면 빈 글자)
 * 주제는 설명에 AI 설명, 분야는 설명에 이름
 */
public record AiCatalogOption(String code, String description, String exampleTerms) {
}
