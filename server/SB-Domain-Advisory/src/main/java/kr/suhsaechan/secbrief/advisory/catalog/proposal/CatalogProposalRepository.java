package kr.suhsaechan.secbrief.advisory.catalog.proposal;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CatalogProposalRepository extends JpaRepository<CatalogProposal, Long> {

    Optional<CatalogProposal> findByKindAndNormalizedName(CatalogTagKind kind, String normalizedName);

    // 근거 기사 연결 (이미 있으면 그대로), 반환은 새로 연결한 수
    @Modifying
    @Query(value = "insert into catalog_proposal_article (proposal_id, article_id, linked_at) "
            + "values (:proposalId, :articleId, :linkedAt) on conflict do nothing", nativeQuery = true)
    int linkArticle(@Param("proposalId") long proposalId, @Param("articleId") long articleId,
                    @Param("linkedAt") Instant linkedAt);

    // 대기 후보 이름: 근거 기사 많은 순 > 최근 본 순 (AI 지시문에 실어 같은 이름을 다시 쓰게)
    @Query(value = """
            select p.display_name from catalog_proposal p
              join catalog_proposal_article pa on pa.proposal_id = p.id
             where p.kind = :kind and p.status = 'PENDING'
             group by p.id, p.display_name, p.last_seen_at
             order by count(*) desc, p.last_seen_at desc
             limit :limit
            """, nativeQuery = true)
    List<String> findPendingDisplayNames(@Param("kind") String kind, @Param("limit") int limit);

    // 근거 기사 id (처리 때 재분류 대상)
    @Query(value = "select article_id from catalog_proposal_article where proposal_id = :proposalId", nativeQuery = true)
    List<Long> findArticleIds(@Param("proposalId") long proposalId);
}
