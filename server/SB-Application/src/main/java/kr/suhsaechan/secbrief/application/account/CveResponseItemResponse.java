package kr.suhsaechan.secbrief.application.account;

import java.time.Instant;
import kr.suhsaechan.secbrief.member.constant.CveResponseStatus;

/**
 * 대응 기록 목록 1줄: CVE ID, 상태, 바꾼 시각, 그 CVE 를 다룬 가장 최근 기사 (기사를 못 찾으면 articleId·title·publisherName 모두 null)
 */
public record CveResponseItemResponse(String cveId, CveResponseStatus status, Instant updatedAt, Long articleId, String title,
                                      String publisherName) {
}
