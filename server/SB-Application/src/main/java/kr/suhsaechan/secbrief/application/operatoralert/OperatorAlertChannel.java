package kr.suhsaechan.secbrief.application.operatoralert;

/**
 * 운영자 알림 채널 1종 (#167): 지금은 관리자 웹 알림, 앱 푸시·메일은 이 인터페이스 구현 빈 하나로 더함
 * 채널 안의 실패는 결과로만 돌려주고 예외를 내지 않음 (한 채널 실패가 다른 채널을 막지 않게)
 */
public interface OperatorAlertChannel {

    /** 바뀌지 않는 code (로그용, 예: WEB_PUSH) */
    String channelCode();

    OperatorAlertDeliveryResult deliver(OperatorAlertMessage message);

    /** 조용한 회복(폰 알림 없는 감시)도 받는 채널인지: 장애 상태를 기록하는 채널만 true */
    default boolean isQuietRecoveryTarget() {
        return false;
    }
}
