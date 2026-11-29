package kr.suhsaechan.secbrief.advisory.catalog;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogTopicRepository extends JpaRepository<CatalogTopic, Long> {

    // 순서 > code 순 (관리자 화면·스냅샷)
    List<CatalogTopic> findAllByOrderByDisplayOrderAscCodeAsc();

    Optional<CatalogTopic> findByCode(String code);
}
