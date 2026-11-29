package kr.suhsaechan.secbrief.member.feedback;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeedbackCategoryRepository extends JpaRepository<FeedbackCategory, Long> {

    // 앱에 주는 종류: 켜진 것만, 순서대로
    List<FeedbackCategory> findAllByIsEnabledTrueOrderBySortOrderAscIdAsc();

    // 관리자 표: 전부, 순서대로
    List<FeedbackCategory> findAllByOrderBySortOrderAscIdAsc();

    Optional<FeedbackCategory> findByCode(String code);

    // 종류 없이 온 제보를 담는 종류 (켜진 기본값 > 없으면 켜진 첫 종류)
    Optional<FeedbackCategory> findFirstByIsEnabledTrueAndIsDefaultTrueOrderBySortOrderAsc();

    boolean existsByCode(String code);
}
