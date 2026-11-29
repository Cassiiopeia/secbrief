package kr.suhsaechan.secbrief.operation.health;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HealthAlertRepository extends JpaRepository<HealthAlert, Long> {

    // 회복 전 항목 전체 (판정 틱이 결과와 맞춰 봄)
    List<HealthAlert> findByStatusIn(Collection<HealthAlertStatus> statuses);

    // 상태별 목록 (관리자 화면, 최근 감지순)
    List<HealthAlert> findByStatusOrderByLastSeenAtDesc(HealthAlertStatus status, Limit limit);

    // 대상 1곳의 감지 기록 (출처 상태 화면, 최근 감지순)
    List<HealthAlert> findByTargetKeyOrderByFirstSeenAtDesc(String targetKey, Limit limit);

    // 종류·대상의 가장 최근 회복 기록 (다시 감지될 때 알림 시각 물려받기)
    Optional<HealthAlert> findTopByMonitorCodeAndTargetKeyAndStatusOrderByResolvedAtDesc(
            String monitorCode, String targetKey, HealthAlertStatus status);

    // 회복 알림 대기 (알린 적 있고 회복 알림 전)
    List<HealthAlert> findByStatusAndNotifiedCountGreaterThanAndRecoveryNotifiedAtIsNull(
            HealthAlertStatus status, int notifiedCount);

    long countByStatus(HealthAlertStatus status);

    // 기준 시각 뒤 회복한 수 (관리자 화면 탭 숫자)
    long countByStatusAndResolvedAtAfter(HealthAlertStatus status, Instant resolvedAfter);
}
