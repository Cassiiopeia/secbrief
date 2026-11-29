package kr.suhsaechan.secbrief.advisory.story.proposal;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoryProposalRepository extends JpaRepository<StoryProposal, Long> {

    Optional<StoryProposal> findBySubjectArticleIdAndTargetArticleId(Long subjectArticleId, Long targetArticleId);

    // 대기 후보: 점수 높은 순 > 최근 본 순
    List<StoryProposal> findAllByStatusOrderByMatchScoreDescLastSeenAtDesc(StoryProposalStatus status, Limit limit);

    // 최근 처리한 후보
    List<StoryProposal> findAllByStatusNotOrderByResolvedAtDescIdDesc(StoryProposalStatus status, Limit limit);

    long countByStatus(StoryProposalStatus status);

    // 근거 기사 연결 (이미 있으면 그대로), 반환은 새로 연결한 수
    @Modifying
    @Query(value = "insert into story_proposal_article (proposal_id, article_id, linked_at) "
            + "values (:proposalId, :articleId, :linkedAt) on conflict do nothing", nativeQuery = true)
    int linkArticle(@Param("proposalId") long proposalId, @Param("articleId") long articleId,
                    @Param("linkedAt") Instant linkedAt);

    // 근거 기사 id (예시 제목·처리 대상)
    @Query(value = "select article_id from story_proposal_article where proposal_id = :proposalId order by article_id",
            nativeQuery = true)
    List<Long> findArticleIds(@Param("proposalId") long proposalId);
}
