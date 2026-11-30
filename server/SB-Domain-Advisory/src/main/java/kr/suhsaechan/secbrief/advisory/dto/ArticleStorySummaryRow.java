package kr.suhsaechan.secbrief.advisory.dto;

/**
 * 목록 묶음 요약 조회 1행: 기사 id, 묶음 id, 묶음 기사 수
 */
public record ArticleStorySummaryRow(Long articleId, Long storyId, int articleCount) {
}
