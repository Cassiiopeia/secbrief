package kr.suhsaechan.secbrief.application.operatoralert;

import java.time.Instant;

/**
 * 운영자 알림 기기 표 1행: 번호, 등록한 관리자, 기기 이름, 푸시 서비스 호스트, 구독 지문(화면이 이 브라우저인지 비교), 등록·성공·실패 시각, 연속 실패 수
 * 구독 주소 원문은 화면에 내보내지 않음 (지문 = SHA-256 앞 16자)
 */
public record OperatorAlertDeviceRow(long id, String adminUsername, String deviceLabel, String pushServiceHost,
                                     String endpointFingerprint, Instant registeredAt, Instant lastSuccessAt,
                                     Instant lastFailureAt, int failureCount) {
}
