package kr.suhsaechan.secbrief.operation.health;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HealthCheckRuleRepository extends JpaRepository<HealthCheckRule, Long> {

    Optional<HealthCheckRule> findByMonitorCodeAndTargetKey(String monitorCode, String targetKey);

    List<HealthCheckRule> findByTargetKey(String targetKey);
}
