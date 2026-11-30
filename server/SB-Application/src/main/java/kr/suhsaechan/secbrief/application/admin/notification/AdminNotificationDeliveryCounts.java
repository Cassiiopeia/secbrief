package kr.suhsaechan.secbrief.application.admin.notification;

/**
 * 알림 기록 1건의 받은 기기 수 (#148): 대상, 접수(받음), 실패, 무효 기기
 * 대상 = 접수 + 실패 + 무효 + 지금 보류 중, 모두 0 이면 기기 수를 남기기 전 기록
 */
public record AdminNotificationDeliveryCounts(int targetCount, int acceptedCount, int failedCount, int unregisteredCount) {

    /** 기기 수를 남긴 기록인지 (#148 이전 기록은 false) */
    public boolean isRecorded() {
        return targetCount > 0 || acceptedCount > 0 || failedCount > 0 || unregisteredCount > 0;
    }
}
