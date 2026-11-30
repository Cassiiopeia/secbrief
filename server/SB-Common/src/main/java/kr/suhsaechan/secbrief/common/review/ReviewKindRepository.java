package kr.suhsaechan.secbrief.common.review;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewKindRepository extends JpaRepository<ReviewKind, Long> {

    Optional<ReviewKind> findByCode(String code);

    List<ReviewKind> findAllByOrderByDisplayOrderAscCodeAsc();
}
