package kr.suhsaechan.secbrief.advisory.story;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArticleStorySeparationRepository extends JpaRepository<ArticleStorySeparation, ArticleStorySeparationId> {

    // 기사 목록이 한쪽에 들어간 쌍 전부 (판정 틱이 한 번에 읽어 메모리에서 확인)
    @Query("select s from ArticleStorySeparation s where s.articleIdLow in :articleIds or s.articleIdHigh in :articleIds")
    List<ArticleStorySeparation> findAllTouching(@Param("articleIds") Collection<Long> articleIds);

    // 자동 정확도 집계: 자동으로 묶였다가 관리자가 나눈 기사 수
    @Query("select count(distinct s.splitArticleId) from ArticleStorySeparation s "
            + "where s.reason = kr.suhsaechan.secbrief.advisory.story.StorySeparationReason.SPLIT and s.isAutoJoinedPair = true")
    long countAutoJoinedSplitArticles();
}
