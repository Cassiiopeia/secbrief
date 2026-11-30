package kr.suhsaechan.secbrief.operation.alert.webpush;

/**
 * 보낼 구독 1개: 구독 주소, 브라우저 공개키(p256dh), 인증값 (모두 브라우저가 준 base64url)
 */
public record WebPushSubscriptionTarget(String endpoint, String p256dhKey, String authSecret) {
}
