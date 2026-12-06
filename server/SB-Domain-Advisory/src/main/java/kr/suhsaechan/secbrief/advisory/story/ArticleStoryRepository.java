package kr.suhsaechan.secbrief.advisory.story;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArticleStoryRepository extends JpaRepository<ArticleStory, Long> {

    // 판정 대상: 최근 게시, 판정 전, 묶는 출처, 임베딩 있음 또는 임베딩 기다림 기한 지남 > 게시 순
    @Query("select new kr.suhsaechan.secbrief.advisory.story.StorySnapshotRow(a.id, a.kind, a.source.code, a.publisherName, "
            + "a.publishedAt, a.aiAnalysisState.subjectName, a.classificationState.productCode, a.title) from Article a "
            + "where a.publishedAt >= :publishedSince and a.source.code not in :excludedSourceCodes "
            + "and not exists (select 1 from ArticleStoryCheck c where c.articleId = a.id) "
            + "and (exists (select 1 from ArticleEmbedding e where e.articleId = a.id) or a.collectedAt <= :embeddingWaitDeadline) "
            + "order by a.publishedAt asc, a.id asc")
    List<StorySnapshotRow> findClusterTargets(@Param("publishedSince") Instant publishedSince,
                                              @Param("embeddingWaitDeadline") Instant embeddingWaitDeadline,
                                              @Param("excludedSourceCodes") Collection<String> excludedSourceCodes,
                                              Limit limit);

    // 비교 대상: 게시 기간 안, 판정 끝난 기사
    @Query("select new kr.suhsaechan.secbrief.advisory.story.StorySnapshotRow(a.id, a.kind, a.source.code, a.publisherName, "
            + "a.publishedAt, a.aiAnalysisState.subjectName, a.classificationState.productCode, a.title) from Article a "
            + "where a.publishedAt between :publishedFrom and :publishedTo and a.source.code not in :excludedSourceCodes "
            + "and exists (select 1 from ArticleStoryCheck c where c.articleId = a.id)")
    List<StorySnapshotRow> findCheckedArticlesPublishedBetween(@Param("publishedFrom") Instant publishedFrom,
                                                               @Param("publishedTo") Instant publishedTo,
                                                               @Param("excludedSourceCodes") Collection<String> excludedSourceCodes);

    // 기사별 CVE ID (article_cve, V0.10.5 트리거가 채움): [기사 id, CVE ID]
    @Query(value = "select article_id, cve_id from article_cve where article_id in (:articleIds)", nativeQuery = true)
    List<Object[]> findCveIdRows(@Param("articleIds") Collection<Long> articleIds);

    // 무시한 같은 사건 후보 대상 키 (공통 검토 큐, 영구 무시: 다시 묶지도 올리지도 않음)
    @Query(value = "select target_key from review_item where kind_code = :kindCode and status = 'IGNORED'", nativeQuery = true)
    List<String> findIgnoredPairTargetKeys(@Param("kindCode") String kindCode);

    // 최근 묶음 (관리자 묶음 탭)
    List<ArticleStory> findAllByOrderByLastPublishedAtDescIdDesc(Limit limit);
}
