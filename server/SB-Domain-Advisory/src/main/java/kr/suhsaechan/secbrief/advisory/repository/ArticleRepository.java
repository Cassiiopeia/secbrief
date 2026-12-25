package kr.suhsaechan.secbrief.advisory.repository;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.catalog.proposal.ProductProposalTargetRow;
import kr.suhsaechan.secbrief.advisory.constant.AiStatus;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ImageStatus;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArticleRepository extends JpaRepository<Article, Long>, JpaSpecificationExecutor<Article> {

    Optional<Article> findByCveId(String cveId);

    Optional<Article> findByOriginalUrl(String originalUrl);

    // KEV 원문 날짜와 긴급 공지의 게시 시각은 다른 기준이므로 각 범위를 따로 비교해요.
    @Query("""
            select a from Article a join fetch a.source
            where a.sourceChangeState.withdrawnAt is null and a.kind in :kinds
              and ((a.isKev = true and a.kevAddedDate >= :weekStart and a.kevAddedDate < :weekEnd)
                or (a.isUrgent = true and a.isPublishedAtEstimated = false
                  and a.publishedAt >= :publishedFrom and a.publishedAt < :publishedBefore))
            order by a.publishedAt desc, a.id desc
            """)
    List<Article> findWeeklySecurityReportArticles(@Param("kinds") List<ArticleKind> kinds,
                                                    @Param("weekStart") LocalDate weekStart,
                                                    @Param("weekEnd") LocalDate weekEnd,
                                                    @Param("publishedFrom") Instant publishedFrom,
                                                    @Param("publishedBefore") Instant publishedBefore);

    // CVE 병합용 행 잠금 조회: 두 출처가 같은 행을 동시에 병합할 때 한쪽 변경이 덮이지 않게 함 (트랜잭션 안에서만)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Article a where a.cveId = :cveId")
    Optional<Article> findByCveIdForUpdate(@Param("cveId") String cveId);

    // 저장돼 있고 더 채울 것이 없는 원문 링크만 (수집 묶음에서 건너뛸 것, 목록 나누기는 ArticleSaveService 가 함)
    // 요약 입력·이미지 주소가 둘 다 없는(NONE) 행은 빼서 다시 수집한 값으로 채울 기회를 줌 (기능 이전에 쌓인 기사)
    @Query("select a.originalUrl from Article a where a.originalUrl in :originalUrls "
            + "and (a.summaryState.status <> kr.suhsaechan.secbrief.advisory.constant.SummaryStatus.NONE "
            + "or a.imageState.status <> kr.suhsaechan.secbrief.advisory.constant.ImageStatus.NONE)")
    List<String> findSettledOriginalUrls(@Param("originalUrls") Collection<String> originalUrls);

    // AI 처리 대기열: 게시일 최신순 (같으면 id 큰 것) limit 건 (새 소식이 오래된 대기 건에 밀리지 않게)
    List<Article> findByAiAnalysisState_StatusOrderByPublishedAtDescIdDesc(AiStatus aiStatus, Limit limit);

    // 이미지 저장 대기열: 최신 항목부터 limit 건 (화면 위쪽에 보이는 기사 먼저)
    List<Article> findByImageState_StatusOrderByIdDesc(ImageStatus imageStatus, Limit limit);

    // 저장된 대표 이미지의 객체 키 (STORED 가 아니면 비어 있음)
    @Query("select a.imageState.objectKey from Article a where a.id = :articleId "
            + "and a.imageState.status = kr.suhsaechan.secbrief.advisory.constant.ImageStatus.STORED")
    Optional<String> findStoredImageObjectKey(@Param("articleId") Long articleId);

    // 알림 판정 대기열: 처리 전 + AI 판단이 끝나 분류된 것, 또는 AI 대기 기한(holdDeadline 이전 수집)을 넘긴 것 (#97: 판단 전에 보내지 않음)
    @Query("select a from Article a join fetch a.source "
            + "where a.urgentNotifiedAt is null "
            + "and ((a.aiAnalysisState.status <> kr.suhsaechan.secbrief.advisory.constant.AiStatus.PENDING and a.classificationState.classifiedAt is not null) "
            + "or a.collectedAt <= :holdDeadline) "
            + "order by a.id asc")
    List<Article> findAlertCandidates(@Param("holdDeadline") Instant holdDeadline, Limit limit);

    // 분류 대기열: 분류 전 + (AI 판단이 끝남 또는 AI 대기 기한을 넘김), 오래된 것부터 (백필·다시 분류 포함)
    @Query("select a from Article a join fetch a.source "
            + "where a.classificationState.classifiedAt is null "
            + "and (a.aiAnalysisState.status <> kr.suhsaechan.secbrief.advisory.constant.AiStatus.PENDING or a.collectedAt <= :holdDeadline) "
            + "order by a.id asc")
    List<Article> findClassificationTargets(@Param("holdDeadline") Instant holdDeadline, Limit limit);

    // 전체 다시 분류 (관리자 화면, 알림 처리 시각은 건드리지 않아 다시 알리지 않음)
    @Modifying
    @Query("update Article a set a.classificationState.classifiedAt = null")
    int requestReclassificationOfAll();

    // 아침 요약 대신 글 후보 (#410): since 이후 수집, 알림 판정이 끝난 주요 글
    @Query("select a from Article a join fetch a.source where a.collectedAt >= :since "
            + "and a.urgentNotifiedAt is not null and a.classificationState.isNotable = true")
    List<Article> findDigestFallbackCandidates(@Param("since") Instant since);

    // 알림을 끈 동안 쌓인 대기 기사: 보내지 않고 처리 표시
    @Modifying
    @Query("update Article a set a.urgentNotifiedAt = :notifiedAt "
            + "where a.urgentNotifiedAt is null and a.collectedAt < :collectedBefore")
    int markUrgentNotifiedCollectedBefore(@Param("collectedBefore") Instant collectedBefore,
                                          @Param("notifiedAt") Instant notifiedAt);

    // 긴급 알림 발송 처리 표시 (받을 기기가 없어도 처리한 것으로 표시)
    @Modifying
    @Query("update Article a set a.urgentNotifiedAt = :notifiedAt where a.id in :articleIds")
    int markUrgentNotified(@Param("articleIds") Collection<Long> articleIds, @Param("notifiedAt") Instant notifiedAt);

    // 수집 시각 since 이후 분류 값 (오늘 새 소식 건수, 최신 수집 먼저)
    @Query("select new kr.suhsaechan.secbrief.advisory.repository.NewArticleTagRow(a.source.code, a.kind, a.isKev, "
            + "a.classificationState.fieldCode, a.classificationState.ecosystemCode, a.classificationState.productCode, a.classificationState.packageName, a.aiAnalysisState.subjectName, a.collectedAt) "
            + "from Article a where a.collectedAt >= :since order by a.collectedAt desc, a.id desc")
    List<NewArticleTagRow> findNewArticleTagRows(@Param("since") Instant since);

    // 수집 시각 [start, end) 기사 (어제 기준 알림 추정)
    @Query("select a from Article a join fetch a.source where a.collectedAt >= :start and a.collectedAt < :end order by a.id asc")
    List<Article> findAllCollectedBetween(@Param("start") Instant start, @Param("end") Instant end);

    // 게시일 start 이후 건수 (오늘·이번 주 건수)
    long countByPublishedAtGreaterThanEqual(Instant start);

    // 긴급 기간이 지난 출처 글의 긴급 표시 해제: sourceCode 출처의 긴급 글 중 게시일이 expiredBefore 이전 (KISA 경보단계, #96)
    @Modifying
    @Query("update Article a set a.isUrgent = false where a.isUrgent = true and a.publishedAt < :expiredBefore "
            + "and a.source.id in (select s.id from Source s where s.code = :sourceCode)")
    int clearUrgentPublishedBefore(@Param("sourceCode") String sourceCode, @Param("expiredBefore") Instant expiredBefore);

    // 주제별 건수: 게시일 [start, end)
    @Query("select new kr.suhsaechan.secbrief.advisory.repository.TopicCount(a.aiAnalysisState.topic, count(a)) "
            + "from Article a where a.publishedAt >= :start and a.publishedAt < :end group by a.aiAnalysisState.topic")
    List<TopicCount> countByTopicBetween(@Param("start") Instant start, @Param("end") Instant end);

    // 키워드별 건수: 게시일 [start, end), 저장된 표기 그대로 (대소문자 합치기는 KeywordTrendQueryService 가 함)
    @Query("select new kr.suhsaechan.secbrief.advisory.repository.KeywordCount(k, count(a)) "
            + "from Article a join a.aiAnalysisState.keywords k where a.publishedAt >= :start and a.publishedAt < :end group by k")
    List<KeywordCount> countByKeywordBetween(@Param("start") Instant start, @Param("end") Instant end);

    // 요약 기록용 행 잠금 조회: 수집 병합(NVD 링크 교체)과 요약 기록이 같은 행의 요약 열을 서로 덮지 않게 함 (트랜잭션 안에서만)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Article a where a.id = :articleId")
    Optional<Article> findByIdForUpdate(@Param("articleId") Long articleId);

    // 요약 대기열: 먼저 할 기사(긴급·KEV·CVSS 9.0 이상·HEADLINE, Article.isHighPriorityForSummary) > NOTABLE > 나머지 > 최신순, limit 건 (#252)
    @Query("select a from Article a "
            + "where a.summaryState.status = kr.suhsaechan.secbrief.advisory.constant.SummaryStatus.PENDING "
            + "order by case when a.isUrgent = true or a.isKev = true or a.cvssScore >= 9.0 "
            + "or a.importance = kr.suhsaechan.secbrief.advisory.constant.ArticleImportance.HEADLINE then 0 "
            + "when a.importance = kr.suhsaechan.secbrief.advisory.constant.ArticleImportance.NOTABLE then 1 else 2 end, "
            + "a.publishedAt desc, a.id desc")
    List<Article> findSummaryTargets(Limit limit);

    // 요약 입력 다시 받기 대상 (서버 다시 요약, 기본 꺼짐): 브리핑 없음 + 요약 입력 없음 + 이전 구조 요약(DONE)·입력 없음(NONE),
    // 다시 받는 출처만 (SourceTextRefetchMethod), beforeId 미만 id 내림차순 (FAILED 는 다시 부르지 않음)
    @Query("select a from Article a "
            + "where a.id < :beforeId and a.summaryState.oneLine is null and a.summaryState.sourceText is null "
            + "and a.summaryState.status in (kr.suhsaechan.secbrief.advisory.constant.SummaryStatus.DONE, "
            + "kr.suhsaechan.secbrief.advisory.constant.SummaryStatus.NONE) "
            + "and a.source.code in :sourceCodes order by a.id desc")
    List<Article> findSourceTextRefetchTargets(@Param("beforeId") long beforeId,
                                               @Param("sourceCodes") Collection<String> sourceCodes, Limit limit);

    // 관련 기사 ID (자기 제외, since 이후): 같은 CVE(0) > 같은 회사·제품(1) > 겹치는 키워드(2, 많은 순) > 같은 주제(3), 같은 순위 안 최신순. 빈 문자열 조건은 건너뜀 (RelatedArticlePolicy)
    // 후보를 인덱스로 먼저 모음 (#136): article_cve, 소문자 이름, 키워드, 같은 주제는 최신 maximumCount 건만 (앞 순위 기사를 빼도 결과 수 같음)
    // 흔한 키워드(기간 기사 수 x genericKeywordRatio, 최소 genericKeywordMinimumCount 건 이상, 기준 건수까지만 셈)는 겹친 키워드로 세지 않음
    // 후보는 materialized + 기사 기본 키 조회: 후보 수 추정이 커져 기간 안 기사 전체를 해시하는 계획 방지
    @Query(nativeQuery = true, value = """
            with viewed_cve as (select unnest(string_to_array(:cveIds, ',')) as cve_id),
                 generic_keyword_limit as (
                     select greatest(:genericKeywordMinimumCount, ceil(:genericKeywordRatio * count(*))) as article_count
                       from article where published_at >= :since),
                 mine as (
                     select k.keyword from article_keyword k
                      where k.article_id = :articleId
                        and (select count(*) from (select 1 from article_keyword other
                                                     join article other_article on other_article.id = other.article_id
                                                    where other.keyword = k.keyword and other_article.published_at >= :since
                                                    limit (select article_count from generic_keyword_limit)) counted)
                            < (select article_count from generic_keyword_limit)),
                 shared as (
                     select other.article_id, count(*) as shared_keyword_count
                       from mine join article_keyword other on other.keyword = mine.keyword
                      where other.article_id <> :articleId
                      group by other.article_id),
                 candidate as materialized (
                     select ac.article_id as id from article_cve ac join viewed_cve v on v.cve_id = ac.cve_id
                     union
                     select a.id from article a
                      where :subjectName <> '' and lower(a.subject_name) = lower(:subjectName) and a.published_at >= :since
                     union
                     select shared.article_id from shared
                     union
                     (select a.id from article a
                       where :topic <> '' and a.topic = :topic and a.published_at >= :since and a.id <> :articleId
                       order by a.published_at desc, a.id desc
                       limit :maximumCount))
            select ranked.id
              from (select a.id, a.published_at,
                           coalesce(shared.shared_keyword_count, 0) as shared_keyword_count,
                           case when exists (select 1 from article_cve ac join viewed_cve v on v.cve_id = ac.cve_id
                                              where ac.article_id = a.id) then 0
                                when :subjectName <> '' and lower(a.subject_name) = lower(:subjectName) then 1
                                when shared.shared_keyword_count is not null then 2
                                when :topic <> '' and a.topic = :topic then 3
                            end as match_rank
                      from candidate c
                      cross join lateral (select * from article where article.id = c.id) a
                      left join shared on shared.article_id = a.id
                     where a.id <> :articleId and a.published_at >= :since) ranked
             where ranked.match_rank is not null
             order by ranked.match_rank, ranked.shared_keyword_count desc, ranked.published_at desc, ranked.id desc
             limit :maximumCount
            """)
    List<Long> findRelatedArticleIds(@Param("articleId") Long articleId, @Param("cveIds") String cveIds,
                                     @Param("subjectName") String subjectName, @Param("topic") String topic,
                                     @Param("since") Instant since,
                                     @Param("genericKeywordRatio") double genericKeywordRatio,
                                     @Param("genericKeywordMinimumCount") int genericKeywordMinimumCount,
                                     @Param("maximumCount") int maximumCount);

    // 대응 모아보기 후보 (자기 제외, 기간·이름은 ResponseGuidePolicy): 같은 CVE(0, cveSince 이후) > 같은 제품 이름(1) > 같은 제조사 공지(2), 같은 순위 안 KEV > CVSS > 최신순
    // 이름 비교: 소문자 + 공백·문장부호를 공백 하나로. 1: 이름 같고 양쪽 다 제조사 공지 아님, 2: 한쪽이 제조사 공지이고 그 이름 = 상대 이름 또는 앞 낱말
    // 1·2 공통: productName 있음, 후보 게시일 [productFrom, productTo], 후보 주제 excludedTopics 밖
    // 후보는 article_cve·게시일 인덱스로 먼저 모음 (#136): 이름 정리 정규식은 제품 기간(±14일) 행에만
    @Query(nativeQuery = true, value = """
            with viewed_cve as (select unnest(string_to_array(:cveIds, ',')) as cve_id),
                 candidate as (
                     select ac.article_id as id from article_cve ac join viewed_cve v on v.cve_id = ac.cve_id
                     union
                     select a.id from article a
                      where :productName <> '' and a.published_at >= :productFrom and a.published_at <= :productTo)
            select ranked.id as "articleId", ranked.match_rank as "matchRank"
              from (select a.id, a.is_kev, a.cvss_score, a.published_at,
                           case when a.published_at >= :cveSince
                                     and exists (select 1 from article_cve ac join viewed_cve v on v.cve_id = ac.cve_id
                                                  where ac.article_id = a.id) then 0
                                when viewed.name = '' or names.name is null or names.name = ''
                                     or a.topic in (:excludedTopics)
                                     or a.published_at < :productFrom or a.published_at > :productTo then null
                                when s.code <> :vendorNoticeSourceCode and not :isViewedVendorNotice
                                     and names.name = viewed.name then 1
                                when s.code = :vendorNoticeSourceCode
                                     and (viewed.name = names.name or viewed.name like names.name || ' %') then 2
                                when :isViewedVendorNotice
                                     and (names.name = viewed.name or names.name like viewed.name || ' %') then 2
                            end as match_rank
                      from candidate c
                      join article a on a.id = c.id
                      join source s on s.id = a.source_id
                      cross join (select btrim(regexp_replace(lower(:productName), '[[:space:][:punct:]]+', ' ', 'g')) as name) viewed
                      cross join lateral (select btrim(regexp_replace(lower(a.subject_name), '[[:space:][:punct:]]+', ' ', 'g')) as name) names
                     where a.id <> :articleId) ranked
             where ranked.match_rank is not null
             order by ranked.match_rank, ranked.is_kev desc, ranked.cvss_score desc nulls last, ranked.published_at desc, ranked.id desc
             limit :maximumCount
            """)
    List<ResponseGuideCandidate> findResponseGuideCandidates(@Param("articleId") Long articleId,
                                                             @Param("cveIds") String cveIds,
                                                             @Param("cveSince") Instant cveSince,
                                                             @Param("productName") String productName,
                                                             @Param("productFrom") Instant productFrom,
                                                             @Param("productTo") Instant productTo,
                                                             @Param("excludedTopics") Collection<String> excludedTopics,
                                                             @Param("vendorNoticeSourceCode") String vendorNoticeSourceCode,
                                                             @Param("isViewedVendorNotice") boolean isViewedVendorNotice,
                                                             @Param("maximumCount") int maximumCount);

    // 제품 후보 모으기 대상: 뉴스 밖, 분류 마침, 제품 미연결, 제목 속 이름 있음
    @Query("select new kr.suhsaechan.secbrief.advisory.catalog.proposal.ProductProposalTargetRow(a.id, a.source.code, "
            + "a.aiAnalysisState.subjectName) from Article a where a.kind <> :newsKind "
            + "and a.classificationState.classifiedAt is not null and a.classificationState.productCode is null "
            + "and a.aiAnalysisState.subjectName is not null order by a.id")
    List<ProductProposalTargetRow> findProductProposalTargets(@Param("newsKind") ArticleKind newsKind);

    // 주제 후보 승인·합치기: 아직 일반 주제인 기사만 새 주제로 (그 사이 다시 판단돼 다른 주제가 된 기사는 그대로)
    @Modifying
    @Query("update Article a set a.aiAnalysisState.topic = :topic where a.id in :articleIds "
            + "and a.aiAnalysisState.topic = :generalTopic")
    int changeGeneralTopic(@Param("articleIds") Collection<Long> articleIds, @Param("topic") String topic,
                           @Param("generalTopic") String generalTopic);

    // 분야 후보 승인·합치기: AI 분야를 그 code 로 + 다시 분류 대기 (분류 틱이 규칙 > AI 분야 순으로 다시 정함)
    @Modifying
    @Query("update Article a set a.classificationState.aiFieldCode = :aiFieldCode, a.classificationState.classifiedAt = null "
            + "where a.id in :articleIds")
    int requestReclassificationWithAiField(@Param("articleIds") Collection<Long> articleIds,
                                           @Param("aiFieldCode") String aiFieldCode);

    // 제품 후보 승인·합치기: 다시 분류 대기 (새 낱말로 제품을 다시 찾음)
    @Modifying
    @Query("update Article a set a.classificationState.classifiedAt = null where a.id in :articleIds")
    int requestReclassification(@Param("articleIds") Collection<Long> articleIds);

    // 주제 다시 판단 대상: 게시일 since 이후 + 그 주제 + AI 마침, 최신순
    @Query("select a.id from Article a where a.publishedAt >= :since and a.aiAnalysisState.topic = :topic "
            + "and a.aiAnalysisState.status = :doneStatus order by a.publishedAt desc, a.id desc")
    List<Long> findAiReanalysisTargetIds(@Param("since") Instant since, @Param("topic") String topic,
                                         @Param("doneStatus") AiStatus doneStatus, Limit limit);

    // 번역 없는 해외 기사 대상: 게시일 since 이후 + 해외 + AI 마침인데 번역 제목이 없음 (번역 검증에서 버려진 건, #323), 최신순
    @Query("select a.id from Article a where a.publishedAt >= :since and a.region = :region "
            + "and a.aiAnalysisState.status = :doneStatus and a.aiAnalysisState.translatedTitle is null "
            + "order by a.publishedAt desc, a.id desc")
    List<Long> findTranslationMissingTargetIds(@Param("since") Instant since, @Param("region") ArticleRegion region,
                                               @Param("doneStatus") AiStatus doneStatus, Limit limit);

    // AI 다시 판단 대기로 (결과는 유지, 시도 0회, 분류도 다시): 알림 처리 시각은 그대로라 다시 알리지 않음
    @Modifying
    @Query("update Article a set a.aiAnalysisState.status = :pendingStatus, a.aiAnalysisState.attemptCount = 0, "
            + "a.classificationState.classifiedAt = null where a.id in :articleIds")
    int requestAiReanalysis(@Param("articleIds") Collection<Long> articleIds, @Param("pendingStatus") AiStatus pendingStatus);

    // 변경 추적 (#153): 받은 NVD 기록의 CVE 중 우리에게 있는 기사 (cve_id 유일)
    @Query("select a from Article a join fetch a.source where a.cveId in :cveIds")
    List<Article> findByCveIdIn(@Param("cveIds") Collection<String> cveIds);

    // 변경 추적 첫 대조 범위: 출처의 가장 이른 게시일 (기사가 없으면 null)
    @Query("select min(a.publishedAt) from Article a where a.source.code = :sourceCode")
    Instant findEarliestPublishedAtBySourceCode(@Param("sourceCode") String sourceCode);

    // 다시 요약 대기열 (#153): 마지막 변경이 settledBefore 이전(같은 날 여러 번 고침을 한 번으로) + 철회 아님, 중요도 높은 순 > 오래 기다린 순
    @Query("select a from Article a "
            + "where a.summaryState.refreshRequestedAt is not null and a.summaryState.refreshRequestedAt <= :settledBefore "
            + "and a.summaryState.sourceText is not null and a.sourceChangeState.withdrawnAt is null "
            + "order by case when a.importance = kr.suhsaechan.secbrief.advisory.constant.ArticleImportance.HEADLINE then 0 "
            + "when a.importance = kr.suhsaechan.secbrief.advisory.constant.ArticleImportance.NOTABLE then 1 else 2 end, "
            + "a.summaryState.refreshRequestedAt asc, a.id asc")
    List<Article> findSummaryRefreshTargets(@Param("settledBefore") Instant settledBefore, Limit limit);

    // 관리자: 다시 요약 대기 수 (기다리는 중 포함)
    @Query("select count(a) from Article a where a.summaryState.refreshRequestedAt is not null")
    long countSummaryRefreshPending();

    // 관리자: 철회 기사 수
    @Query("select count(a) from Article a where a.sourceChangeState.withdrawnAt is not null")
    long countWithdrawn();

    // EPSS 대상 (#153): CVE 가 있고 철회되지 않은 기사의 CVE (중복 없음, cve_id 유일)
    @Query("select a.cveId from Article a where a.cveId is not null and a.sourceChangeState.withdrawnAt is null order by a.id desc")
    List<String> findEpssTargetCveIds();

    // EPSS 반영: CVE 1건의 점수·백분위·기준일 (FIRST 원문 값)
    @Modifying
    @Query("update Article a set a.epssState.score = :score, a.epssState.percentile = :percentile, "
            + "a.epssState.scoredOn = :scoredOn where a.cveId = :cveId")
    int updateEpss(@Param("cveId") String cveId, @Param("score") BigDecimal score,
                   @Param("percentile") BigDecimal percentile, @Param("scoredOn") LocalDate scoredOn);

    // 관리자: 가장 최근 EPSS 기준일 (받은 적 없으면 null)
    @Query("select max(a.epssState.scoredOn) from Article a")
    LocalDate findLatestEpssScoredOn();

    // 브리핑 일괄 품질 점검 대상 (#164): 저장된 브리핑(DONE + 한 줄 결론) 중 아직 점검 안 한 것, 최신 id 부터
    @Query("select a from Article a join fetch a.source "
            + "where a.summaryState.status = kr.suhsaechan.secbrief.advisory.constant.SummaryStatus.DONE "
            + "and a.summaryState.oneLine is not null and a.summaryState.qualityCheckedAt is null order by a.id desc")
    List<Article> findBriefQualityCheckTargets(Limit limit);
}
