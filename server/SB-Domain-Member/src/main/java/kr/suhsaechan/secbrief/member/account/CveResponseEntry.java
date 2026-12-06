package kr.suhsaechan.secbrief.member.account;

import java.time.Instant;
import kr.suhsaechan.secbrief.member.constant.CveResponseStatus;

/**
 * 대응 기록 1건: CVE ID, 상태, 바꾼 시각, 그 CVE 를 다룬 가장 최근 기사 번호 (철회 제외, 없으면 null)
 */
public record CveResponseEntry(String cveId, CveResponseStatus status, Instant updatedAt, Long latestArticleId) {
}
