package kr.suhsaechan.secbrief.operation.alert;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OperatorAlertDispatchRepository extends JpaRepository<OperatorAlertDispatch, Long> {

    // 기준 시각 뒤에 보낸 감지 알림 수 (한 시간 상한, 시험 알림 제외)
    long countBySentAtAfterAndIsTestFalse(Instant sentAfter);

    List<OperatorAlertDispatch> findAllByOrderBySentAtDesc(Limit limit);
}
