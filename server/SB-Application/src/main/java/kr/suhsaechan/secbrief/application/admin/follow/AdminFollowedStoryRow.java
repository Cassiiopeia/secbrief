package kr.suhsaechan.secbrief.application.admin.follow;

/**
 * 관심 많은 사안 1행: 대표 기사 번호·제목, 지금 따라가는 계정 수(전체·최근 7일에 따라간 수)
 * 계정 번호·이름 없이 건수만
 */
public record AdminFollowedStoryRow(long representativeArticleId, String displayTitle, long totalFollowerCount,
                                    long recent7DaysFollowerCount) {
}
