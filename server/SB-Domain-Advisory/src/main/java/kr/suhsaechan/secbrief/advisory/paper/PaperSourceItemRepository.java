package kr.suhsaechan.secbrief.advisory.paper;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaperSourceItemRepository extends JpaRepository<PaperSourceItem, Long> {

    boolean existsBySourceIdAndExternalId(Long sourceId, String externalId);

    Optional<PaperSourceItem> findFirstBySourceIdAndExternalId(Long sourceId, String externalId);

    /** 이 출처에서 이미 받은 식별자 (묶음 조회) */
    @Query("select i.externalId from PaperSourceItem i where i.sourceId = :sourceId and i.externalId in :externalIds")
    List<String> findExistingExternalIds(@Param("sourceId") Long sourceId,
                                         @Param("externalIds") Collection<String> externalIds);
}
