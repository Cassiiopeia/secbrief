package kr.suhsaechan.secbrief.application.operatoralert;

/**
 * 운영자 알림 1통: 제목, 내용(여러 줄), 누르면 열 관리자 경로, 묶은 감지 항목 수, 수준, 회복 뒤 남은 이상 건수
 * openCount: 회복이 담긴 알림에만, null 이면 보내지 않음
 */
public record OperatorAlertMessage(String title, String body, String openPath, int alertCount, OperatorAlertLevel level,
                                   Integer openCount) {

    // 회복이 없는 알림
    public OperatorAlertMessage(String title, String body, String openPath, int alertCount, OperatorAlertLevel level) {
        this(title, body, openPath, alertCount, level, null);
    }

    public OperatorAlertMessage withOpenCount(int remainingCount) {
        return new OperatorAlertMessage(title, body, openPath, alertCount, level, remainingCount);
    }
}
