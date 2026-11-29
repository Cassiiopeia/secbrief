package kr.suhsaechan.secbrief.application.admin.health;

import kr.suhsaechan.secbrief.operation.health.HealthAlertStatus;

/**
 * 상태 탭 1개: 상태, 이름, 건수 (회복은 최근 7일)
 */
public record AdminHealthStatusTab(HealthAlertStatus status, String label, long count) {
}
