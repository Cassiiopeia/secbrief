package kr.suhsaechan.secbrief.advisory.change;

/**
 * 변경 종류별 건수 1줄 (관리자): 종류, 첫 채우기 여부, 건수
 */
public record ArticleChangeKindCount(ArticleChangeKind changeKind, boolean isBackfill, long changeCount) {
}
