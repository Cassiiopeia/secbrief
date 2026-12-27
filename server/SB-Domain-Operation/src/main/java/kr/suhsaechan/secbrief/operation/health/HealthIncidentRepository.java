package kr.suhsaechan.secbrief.operation.health;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HealthIncidentRepository extends JpaRepository<HealthIncident, Long> {

    // 진행 중 기록 전체 (판정 틱이 결과와 맞춰 봄, 최근 감지순)
    List<HealthIncident> findByResolvedAtIsNullOrderByLastSeenAtDesc();

    // 기준 시각 뒤 회복한 기록 (관리자 화면, 최근 회복순)
    List<HealthIncident> findByResolvedAtAfterOrderByResolvedAtDesc(Instant resolvedAfter, Limit limit);

    // 대상 1곳의 감지 기록 (출처 상태 화면, 최근 감지순)
    List<HealthIncident> findByTargetKeyOrderByFirstSeenAtDesc(String targetKey, Limit limit);

    // 감시 항목·대상의 가장 최근 회복 기록 (다시 감지될 때 알림 시각 물려받기)
    Optional<HealthIncident> findTopByMonitorCodeAndTargetKeyAndResolvedAtIsNotNullOrderByResolvedAtDesc(
            String monitorCode, String targetKey);

    // 회복 알림 대기 (알린 적 있고 회복 알림 전)
    List<HealthIncident> findByResolvedAtIsNotNullAndNotifiedCountGreaterThanAndRecoveryNotifiedAtIsNull(int notifiedCount);

    // 한 번도 알리지 못한 채 회복한 알림 대상 중 기준 시각 뒤에 회복한 것
    @Query("select incident from HealthIncident incident where incident.resolvedAt is not null"
            + " and incident.isAlertPending = true and incident.isOperatorAlertTarget = true"
            + " and incident.resolvedAt > :resolvedAfter")
    List<HealthIncident> findRecoveredBeforeAlert(@Param("resolvedAfter") Instant resolvedAfter);
}
