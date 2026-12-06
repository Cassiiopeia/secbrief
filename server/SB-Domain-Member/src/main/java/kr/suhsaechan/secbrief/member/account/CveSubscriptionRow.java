package kr.suhsaechan.secbrief.member.account;

import java.time.Instant;

/**
 * 구독 목록 1행: CVE, 그 기사, 구독 시각, 마지막 변경 시각(변경 없으면 null)
 */
public record CveSubscriptionRow(String cveId, long articleId, Instant subscribedAt, Instant lastChangedAt) {
}
