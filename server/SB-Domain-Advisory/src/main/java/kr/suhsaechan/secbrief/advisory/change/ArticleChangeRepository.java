package kr.suhsaechan.secbrief.advisory.change;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 원문 변경 이력 조회: 기사 상세 (첫 채우기 제외, 최신순), 관리자 (기간 안 종류별 건수, 최근 변경)
 */
public interface ArticleChangeRepository extends JpaRepository<ArticleChange, Long> {

    // 기사 상세의 바뀐 내용: 첫 채우기 제외, 최신순 (같은 감지 시각 안에서는 저장 순서 = 화면 순서) limit 건
    List<ArticleChange> findByArticleIdAndIsBackfillFalseOrderByDetectedAtDescIdAsc(Long articleId, Limit limit);

    // CVE 변경 알림: 마지막으로 알린 변경 번호 뒤의 새 변경 (첫 채우기 제외, 저장 순서, #327)
    List<ArticleChange> findByArticleIdAndIsBackfillFalseAndIdGreaterThanOrderByIdAsc(Long articleId, Long changeId);

    // 관리자 종류별 건수 (since 이후, 첫 채우기 포함 여부는 별도 열)
    @Query("select new kr.suhsaechan.secbrief.advisory.change.ArticleChangeKindCount(c.changeKind, c.isBackfill, count(c)) "
            + "from ArticleChange c where c.detectedAt >= :since group by c.changeKind, c.isBackfill")
    List<ArticleChangeKindCount> countByKindSince(@Param("since") Instant since);

    // 관리자 기간 안 바뀐 기사 수 (첫 채우기 제외)
    @Query("select count(distinct c.articleId) from ArticleChange c where c.detectedAt >= :since and c.isBackfill = false")
    long countChangedArticlesSince(@Param("since") Instant since);

    // 관리자 최근 변경 (첫 채우기 제외, 최신순)
    List<ArticleChange> findByIsBackfillFalseOrderByDetectedAtDescIdAsc(Limit limit);
}
