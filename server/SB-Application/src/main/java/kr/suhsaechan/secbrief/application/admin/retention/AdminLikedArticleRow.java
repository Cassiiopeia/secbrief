package kr.suhsaechan.secbrief.application.admin.retention;

/**
 * 좋아요 많은 기사 1행: 기사 번호, 표시 제목(번역 > 원문), 기간 좋아요 수, 전체 좋아요 수
 */
public record AdminLikedArticleRow(long articleId, String displayTitle, long periodLikeCount, long totalLikeCount) {
}
