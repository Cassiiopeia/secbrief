package kr.suhsaechan.secbrief.application.admin.interest;

import java.time.Instant;

/**
 * 기사 전체 다시 분류 실행 1건 (관리자 기록 CATALOG_RECLASSIFY): 시각, 관리자, 내용(articles=건수)
 */
public record AdminReclassifyRunRow(Instant requestedAt, String adminUsername, String detail) {
}
