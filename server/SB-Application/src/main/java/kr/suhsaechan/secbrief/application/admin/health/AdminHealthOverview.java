package kr.suhsaechan.secbrief.application.admin.health;

import java.util.List;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertDeviceRow;
import kr.suhsaechan.secbrief.operation.alert.OperatorAlertDispatch;
import kr.suhsaechan.secbrief.operation.health.HealthAlertStatus;

/**
 * 이상 감지 화면 묶음: 고른 상태·탭, 감지 항목 표, 감시 켜짐·알림 켜짐, 알림 기기, 최근 보낸 알림, 감시 항목 안내
 */
public record AdminHealthOverview(HealthAlertStatus selectedStatus, List<AdminHealthStatusTab> statusTabs,
                                  List<AdminHealthAlertRow> alertRows, boolean isHealthCheckEnabled,
                                  boolean isOperatorAlertEnabled, List<OperatorAlertDeviceRow> deviceRows,
                                  List<OperatorAlertDispatch> recentDispatches, List<AdminHealthMonitorRow> monitorRows) {
}
