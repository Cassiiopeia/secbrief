package kr.suhsaechan.secbrief.operation.alert.webpush;

/**
 * 웹 알림 1건 결과 3개: DELIVERED 푸시 서비스 접수(2xx), SUBSCRIPTION_GONE 구독 없어짐(404·410: 지움), FAILED 그 밖 실패(다음에 다시)
 */
public enum WebPushSendResult {
    DELIVERED,
    SUBSCRIPTION_GONE,
    FAILED
}
