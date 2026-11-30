package kr.suhsaechan.secbrief.advisory.story;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArticleStoryCheckRepository extends JpaRepository<ArticleStoryCheck, Long> {

    // 판정 다시 하기: 이 게시일 이후 기사 중 묶음에 없는 기사의 판정 표시를 지움 (묶인 기사·관리자 결정은 그대로)
    @Modifying
    @Query(value = """
            delete from article_story_check c using article a
             where a.id = c.article_id and a.published_at >= :publishedSince
               and not exists (select 1 from article_story_member m where m.article_id = c.article_id)
            """, nativeQuery = true)
    int deleteUngroupedChecksPublishedSince(@Param("publishedSince") Instant publishedSince);
}
