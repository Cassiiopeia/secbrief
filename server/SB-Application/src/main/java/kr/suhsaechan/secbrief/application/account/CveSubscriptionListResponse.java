package kr.suhsaechan.secbrief.application.account;

import java.util.List;

public record CveSubscriptionListResponse(List<CveSubscriptionItemResponse> items) {
}
