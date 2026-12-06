package kr.suhsaechan.secbrief.application.admin.health;

import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorSummaryRow;
import java.util.List;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertDeviceRow;
import kr.suhsaechan.secbrief.operation.alert.OperatorAlertDispatch;

/**
 * 이상 감지 화면 묶음: 진행 중 이상·참고(조용함, 한 줄로 묶어 표시)·최근 7일 회복한 감지 기록, 처리 대기 수·처리 화면(공통 검토 큐), 감시 켜짐·알림 켜짐, 알림 기기, 최근 보낸 알림, 감시 항목 안내, 최근 24시간 서버 오류, 관제소 연결 여부
 */
public record AdminHealthOverview(List<AdminHealthIncidentRow> activeRows, List<AdminHealthIncidentRow> noticeRows, List<AdminHealthIncidentRow> recentResolvedRows,
                                  long pendingReviewCount, String reviewAdminPath, boolean isHealthCheckEnabled,
                                  boolean isOperatorAlertEnabled, List<OperatorAlertDeviceRow> deviceRows,
                                  List<OperatorAlertDispatch> recentDispatches, List<AdminHealthMonitorRow> monitorRows,
                                  List<ServerErrorSummaryRow> serverErrorRows,
                                  boolean isControlTowerConnected) {

    /** 운영자 알림을 받을 곳이 하나라도 있는지 (관제소 또는 등록한 브라우저) */
    public boolean hasAlertRecipient() {
        return isControlTowerConnected || !deviceRows.isEmpty();
    }
}
