package kr.suhsaechan.secbrief.application.admin.sourcechange;

import kr.suhsaechan.secbrief.advisory.change.ArticleChangeKind;

/**
 * 변경 종류 1줄 (최근 7일): 종류, 라벨, 화면 변경 건수, 첫 채우기 건수
 */
public record AdminSourceChangeKindRow(ArticleChangeKind kind, String label, long visibleCount, long backfillCount) {
}
