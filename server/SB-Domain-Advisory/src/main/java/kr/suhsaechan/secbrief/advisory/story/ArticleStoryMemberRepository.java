package kr.suhsaechan.secbrief.advisory.story;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.dto.ArticleStorySummaryRow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArticleStoryMemberRepository extends JpaRepository<ArticleStoryMember, Long> {

    List<ArticleStoryMember> findAllByStoryId(Long storyId);

    List<ArticleStoryMember> findAllByStoryIdIn(Collection<Long> storyIds);

    List<ArticleStoryMember> findAllByArticleIdIn(Collection<Long> articleIds);

    // 목록 묶음 요약 한 번에 (기사 수와 상관없이 조회 1회)
    @Query("select new kr.suhsaechan.secbrief.advisory.dto.ArticleStorySummaryRow(m.articleId, s.id, s.articleCount) "
            + "from ArticleStoryMember m, ArticleStory s where s.id = m.storyId and m.articleId in :articleIds")
    List<ArticleStorySummaryRow> findSummaryRows(@Param("articleIds") Collection<Long> articleIds);

    // 알림 중복 방지: 후보 기사의 같은 묶음 형제가 실린 알림함 기록 [후보 기사 id, 묶음 id, 받은 기기 id(공통 기록은 null)], 기록 시각 이후만
    @Query(value = """
            select distinct candidate.article_id, candidate.story_id, n.push_device_id from article_story_member candidate
              join article_story_member sibling on sibling.story_id = candidate.story_id and sibling.article_id <> candidate.article_id
              join notification_article notified on notified.article_id = sibling.article_id
              join notification n on n.id = notified.notification_id
             where candidate.article_id in (:articleIds) and n.created_at >= :notifiedSince
            """, nativeQuery = true)
    List<Object[]> findNotifiedSiblingRows(@Param("articleIds") Collection<Long> articleIds,
                                           @Param("notifiedSince") Instant notifiedSince);

    // 후보 처리 자동 정리: 두 기사가 이미 같은 묶음이면 MERGED (관리자 합치기·다른 후보 묶기로 이어짐)
    @Modifying
    @Query(value = """
            update story_proposal p set status = 'MERGED', resolved_story_id = subject.story_id, resolved_at = :resolvedAt,
                   updated_at = (now() at time zone 'Asia/Seoul')
              from article_story_member subject, article_story_member target
             where p.status = 'PENDING' and subject.article_id = p.subject_article_id and target.article_id = p.target_article_id
               and subject.story_id = target.story_id
            """, nativeQuery = true)
    int resolveProposalsAlreadyInSameStory(@Param("resolvedAt") Instant resolvedAt);
}
