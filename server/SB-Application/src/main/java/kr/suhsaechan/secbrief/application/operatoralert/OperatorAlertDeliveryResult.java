package kr.suhsaechan.secbrief.application.operatoralert;

/**
 * 채널 1개 전달 결과: 받는 기기 수, 성공 수, 실패 수 (구독이 없어져 지운 기기는 실패로 셈)
 */
public record OperatorAlertDeliveryResult(int recipientCount, int successCount, int failureCount) {

    public static final OperatorAlertDeliveryResult NO_RECIPIENT = new OperatorAlertDeliveryResult(0, 0, 0);

    public OperatorAlertDeliveryResult plus(OperatorAlertDeliveryResult other) {
        return new OperatorAlertDeliveryResult(recipientCount + other.recipientCount, successCount + other.successCount,
                failureCount + other.failureCount);
    }

    /** 받는 기기가 있는데 한 곳도 받지 못함 (다음 판정 때 다시 보냄) */
    public boolean isUndelivered() {
        return recipientCount > 0 && successCount == 0;
    }
}
