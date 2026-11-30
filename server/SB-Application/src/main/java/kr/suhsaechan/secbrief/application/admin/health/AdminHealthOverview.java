package kr.suhsaechan.secbrief.application.admin.health;

import java.util.List;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertDeviceRow;
import kr.suhsaechan.secbrief.operation.alert.OperatorAlertDispatch;

/**
 * 이상 감지 화면 묶음: 진행 중·최근 7일 회복한 감지 기록, 처리 대기 수·처리 화면(공통 검토 큐), 감시 켜짐·알림 켜짐, 알림 기기, 최근 보낸 알림, 감시 항목 안내
 */
public record AdminHealthOverview(List<AdminHealthIncidentRow> activeRows, List<AdminHealthIncidentRow> recentResolvedRows,
                                  long pendingReviewCount, String reviewAdminPath, boolean isHealthCheckEnabled,
                                  boolean isOperatorAlertEnabled, List<OperatorAlertDeviceRow> deviceRows,
                                  List<OperatorAlertDispatch> recentDispatches, List<AdminHealthMonitorRow> monitorRows) {
}
