package kr.suhsaechan.secbrief.common.review;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewItemRepository extends JpaRepository<ReviewItem, Long> {

    // 처리 1건: 행 잠금 (두 관리자가 같은 후보를 동시에 처리하지 않게)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from ReviewItem item where item.id = :itemId")
    Optional<ReviewItem> findByIdForUpdate(@Param("itemId") long itemId);

    Optional<ReviewItem> findByKindCodeAndTargetKey(String kindCode, String targetKey);

    // 대기 대상 표기: 근거 많은 순 > 최근 본 순 (예: AI 지시문에 실어 같은 이름을 다시 쓰게)
    @Query(value = """
            select display_name from review_item
             where kind_code = :kindCode and status = 'PENDING' and evidence_count > 0
             order by evidence_count desc, last_seen_at desc, id desc
             limit :limit
            """, nativeQuery = true)
    List<String> findPendingDisplayNames(@Param("kindCode") String kindCode, @Param("limit") int limit);

    // 근거 기사 id (기사 근거만, 처리 때 재분류 대상 등)
    @Query(value = "select article_id from review_item_evidence where item_id = :itemId and article_id is not null "
            + "order by article_id", nativeQuery = true)
    List<Long> findEvidenceArticleIds(@Param("itemId") long itemId);
}
