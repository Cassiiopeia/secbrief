package kr.suhsaechan.secbrief.application.account;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * CVE 변경 알림 켜기·끄기 응답: CVE, 그 기사, 지금 구독 상태
 */
public record CveSubscriptionResponse(String cveId, long articleId, @JsonProperty("isSubscribed") boolean isSubscribed) {
}
