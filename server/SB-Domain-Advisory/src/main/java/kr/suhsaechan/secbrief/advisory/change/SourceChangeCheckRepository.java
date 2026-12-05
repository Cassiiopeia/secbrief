package kr.suhsaechan.secbrief.advisory.change;

import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.constant.CollectStatus;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 변경 추적 실행 기록 조회: 종류별 마지막 성공·마지막 시도 (다음 범위, 관리자 신호), 최근 기록 (관리자 표)
 */
public interface SourceChangeCheckRepository extends JpaRepository<SourceChangeCheck, Long> {

    Optional<SourceChangeCheck> findTopByCheckKindInAndStatusOrderByWindowEndDesc(List<SourceChangeCheckKind> checkKinds,
                                                                                   CollectStatus status);

    // 이어 읽을 위치가 남은 마지막 기록 (실패·중단한 실행)
    Optional<SourceChangeCheck> findTopByCheckKindAndResumeWindowStartIsNotNullOrderByIdDesc(SourceChangeCheckKind checkKind);

    Optional<SourceChangeCheck> findTopByCheckKindInOrderByStartedAtDesc(List<SourceChangeCheckKind> checkKinds);

    List<SourceChangeCheck> findAllByOrderByStartedAtDesc(Limit limit);
}
