package kr.suhsaechan.secbrief.application.operatoralert;

/**
 * 운영자 알림 1통: 제목, 내용(여러 줄), 누르면 열 관리자 경로, 묶은 감지 항목 수, 수준
 */
public record OperatorAlertMessage(String title, String body, String openPath, int alertCount, OperatorAlertLevel level) {
}
