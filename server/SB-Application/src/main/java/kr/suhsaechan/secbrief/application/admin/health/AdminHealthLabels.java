package kr.suhsaechan.secbrief.application.admin.health;

import kr.suhsaechan.secbrief.operation.health.HealthAlertStatus;

/**
 * 이상 감지 상태 > 화면 이름 (탭·배지 공용)
 */
public final class AdminHealthLabels {

    private AdminHealthLabels() {
    }

    public static String ofStatus(HealthAlertStatus status) {
        return switch (status) {
            case PENDING -> "처리 대기";
            case ACKNOWLEDGED -> "확인함";
            case IGNORED -> "무시 중";
            case RESOLVED -> "회복";
        };
    }
}
