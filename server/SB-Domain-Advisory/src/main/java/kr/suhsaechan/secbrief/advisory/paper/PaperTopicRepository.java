package kr.suhsaechan.secbrief.advisory.paper;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaperTopicRepository extends JpaRepository<PaperTopic, Long> {

    List<PaperTopic> findAllByOrderByDisplayOrderAscIdAsc();

    Optional<PaperTopic> findByCode(String code);

    boolean existsByCode(String code);
}
