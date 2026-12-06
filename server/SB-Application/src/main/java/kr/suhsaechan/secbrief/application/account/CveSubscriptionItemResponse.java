package kr.suhsaechan.secbrief.application.account;

import java.time.Instant;

/**
 * 구독 CVE 1건: CVE, 그 기사(한국어 제목 우선)·출처, 구독 시각, 마지막 변경 시각(없으면 null)
 */
public record CveSubscriptionItemResponse(String cveId, long articleId, String title, String sourceName, Instant subscribedAt,
                                          Instant lastChangedAt) {
}
