package kr.suhsaechan.secbrief.advisory.paper;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 논문 저장소: 같은 논문(DOI·제목 키) 찾기, 요약 대기열, 주간 집계, 묶음 알림 후보
 * 목록·검색 조건은 PaperSpecifications
 */
public interface PaperRepository extends JpaRepository<Paper, Long>, JpaSpecificationExecutor<Paper> {

    Optional<Paper> findFirstByDoiOrderByIdAsc(String doi);

    Optional<Paper> findFirstByTitleKeyOrderByIdAsc(String titleKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Paper p where p.id = :paperId")
    Optional<Paper> findByIdForUpdate(@Param("paperId") Long paperId);

    /** 요약 대기 (최신 게시 먼저, 숨긴 논문 제외) */
    @Query("select p from Paper p join fetch p.source where p.summaryStatus = :status and p.hiddenAt is null "
            + "order by p.publishedAt desc, p.id desc")
    List<Paper> findSummaryTargets(@Param("status") PaperSummaryStatus status, Limit limit);

    long countBySummaryStatus(PaperSummaryStatus status);

    /**
     * 초록 다시 받기 대상 (#221): 초록 없음 + 숨기지 않음 + 고른 출처 + 시도 안 했거나 retryBefore 전에 시도
     * 시도 안 한 논문 먼저, 그다음 최신 게시 먼저
     */
    @Query("select p from Paper p join fetch p.source where p.summaryStatus = kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus.NO_ABSTRACT "
            + "and p.abstractText is null and p.hiddenAt is null and p.source.id in :sourceIds "
            + "and (p.abstractFetchAttemptedAt is null or p.abstractFetchAttemptedAt < :retryBefore) "
            + "order by p.abstractFetchAttemptedAt asc nulls first, p.publishedAt desc, p.id desc")
    List<Paper> findAbstractFetchTargets(@Param("sourceIds") Collection<Long> sourceIds,
                                         @Param("retryBefore") Instant retryBefore, Limit limit);

    /** 초록 다시 받기 남은 대상 수 (#225, 관리자 상태 줄): findAbstractFetchTargets 와 같은 조건 */
    @Query("select count(p) from Paper p where p.summaryStatus = kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus.NO_ABSTRACT "
            + "and p.abstractText is null and p.hiddenAt is null and p.source.id in :sourceIds "
            + "and (p.abstractFetchAttemptedAt is null or p.abstractFetchAttemptedAt < :retryBefore)")
    long countAbstractFetchTargets(@Param("sourceIds") Collection<Long> sourceIds, @Param("retryBefore") Instant retryBefore);

    /** since 이후 초록 다시 받기를 시도한 논문 수 (#225): 오늘 처리 수를 재시작과 상관없이 셈 */
    long countByAbstractFetchAttemptedAtGreaterThanEqual(Instant since);

    /** 제목 분류 대기: 초록 없음 + 아직 분류 안 함 (최신 게시 먼저, 숨긴 논문 제외) */
    @Query("select p from Paper p where p.summaryStatus = kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus.NO_ABSTRACT "
            + "and p.titleClassifiedAt is null and p.hiddenAt is null order by p.publishedAt desc, p.id desc")
    List<Paper> findTitleClassificationTargets(Limit limit);

    /** 기간 안 게시 논문 수 (분야별, 숨긴 논문 제외): [start, end) */
    @Query("select p.topicCode as topicCode, count(p) as paperCount from Paper p "
            + "where p.publishedAt >= :start and p.publishedAt < :end and p.hiddenAt is null group by p.topicCode")
    List<PaperTopicCount> countByTopicPublishedBetween(@Param("start") Instant start, @Param("end") Instant end);

    /** 기간 안 요약 끝난 분야 논문 (최신 게시 먼저): 트렌드 대표 논문·단락 입력 */
    @Query("select p from Paper p where p.topicCode = :topicCode and p.publishedAt >= :start and p.publishedAt < :end "
            + "and p.hiddenAt is null and p.summaryStatus = kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus.DONE "
            + "order by p.publishedAt desc, p.id desc")
    List<Paper> findSummarizedInTopicBetween(@Param("topicCode") String topicCode, @Param("start") Instant start,
                                             @Param("end") Instant end, Limit limit);

    /** 묶음 알림 후보: 수집 시각이 since 이후, 요약 끝남 또는 제목 분류 끝남, 숨기지 않음 (최신 게시 먼저) */
    @Query("select p from Paper p join fetch p.source where p.collectedAt >= :since and p.hiddenAt is null "
            + "and (p.summaryStatus = kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus.DONE "
            + "or p.titleClassifiedAt is not null) order by p.publishedAt desc, p.id desc")
    List<Paper> findSummarizedCollectedSince(@Param("since") Instant since, Limit limit);

    @Query("select p from Paper p join fetch p.source where p.id in :paperIds")
    List<Paper> findAllWithSourceByIdIn(@Param("paperIds") Collection<Long> paperIds);
}
