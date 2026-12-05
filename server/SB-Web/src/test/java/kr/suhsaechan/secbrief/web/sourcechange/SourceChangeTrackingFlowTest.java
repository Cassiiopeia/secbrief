package kr.suhsaechan.secbrief.web.sourcechange;

import kr.suhsaechan.secbrief.advisory.constant.CollectStatus;
import static org.mockito.ArgumentMatchers.endsWith;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.change.ArticleChange;
import kr.suhsaechan.secbrief.advisory.change.ArticleChangeKind;
import kr.suhsaechan.secbrief.advisory.change.ArticleChangeRepository;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheck;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheckKind;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheckRepository;
import kr.suhsaechan.secbrief.advisory.collector.CollectedArticle;
import kr.suhsaechan.secbrief.advisory.collector.FeedHttpClient;
import kr.suhsaechan.secbrief.advisory.collector.NvdRequestThrottle;
import kr.suhsaechan.secbrief.advisory.collector.NvdResponseParser;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.dto.ArticleDetailResponse;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;
import kr.suhsaechan.secbrief.advisory.dto.ArticleSearchCondition;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactLabel;
import kr.suhsaechan.secbrief.advisory.policy.ArticleNormalizer;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.advisory.service.ArticleDetailQueryService;
import kr.suhsaechan.secbrief.advisory.service.ArticleQueryService;
import kr.suhsaechan.secbrief.advisory.service.ArticleSaveService;
import kr.suhsaechan.secbrief.advisory.service.TodayQueryService;
import kr.suhsaechan.secbrief.advisory.search.ArticleSearchService;
import kr.suhsaechan.secbrief.advisory.dto.TodayResponse;
import kr.suhsaechan.secbrief.advisory.summary.ArticleBrief;
import kr.suhsaechan.secbrief.application.sourcechange.EpssRefreshService;
import kr.suhsaechan.secbrief.application.sourcechange.NvdChangeTrackService;
import kr.suhsaechan.secbrief.application.sourcechange.NvdVersionRangeBackfillService;
import kr.suhsaechan.secbrief.application.summary.ArticleSummaryProcessService;
import kr.suhsaechan.secbrief.application.summary.ArticleSummaryResultRecorder;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Limit;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 원문 변경 추적 전체 흐름 (#153, 실제 DB): 변경 감지(첫 대조 게시일 범위 > 수정일 범위) > 사실 값 갱신·이력 > 다시 요약 여부 > 상세·목록 응답
 * 예전 행(사실 값·해시 없음) 첫 채우기, 게시 뒤 9.0 이상이 된 최근 CVE 저장, 철회 목록 제외, 같은 수정 반복 무시, 실패 시 범위 유지, EPSS
 * 운영 실측 사례 값을 씀 (CVSS 9.3 > 8.7, Visforms 5.6.4 > 5.6.5)
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(SourceChangeTrackingFlowTest.TestClockConfig.class)
class SourceChangeTrackingFlowTest extends PostgresContainerTestSupport {

    private static final Instant NOW = Instant.parse("2026-11-29T03:00:00Z");
    private static final String TRACKED_CVE_ID = "CVE-2026-129402";
    private static final String LATE_CRITICAL_CVE_ID = "CVE-2026-133303";
    private static final String OLD_CRITICAL_CVE_ID = "CVE-2019-0001";
    private static final String DESCRIPTION = "Unauthenticated SQL injection in reload task in Visforms extension "
            + "1.0.0-5.6.4, 6.0.0-6.2.1 - Input placeholders in SQL field definitions are not escaped.";
    private static final String CHANGED_DESCRIPTION = "Unauthenticated SQL injection in reload task in Visforms extension "
            + "1.0.0-5.6.5, 6.0.0-6.2.2 - Input placeholders in SQL field definitions are not escaped.";
    private static final ArticleBrief BRIEF = new ArticleBrief("Visforms 확장에서 SQL 주입이 가능해요.",
            "Visforms 확장의 reload 작업에 SQL 주입 취약점이 있어요.", null, List.of(), List.of());

    @MockitoBean
    private FeedHttpClient feedHttpClient;
    @Autowired
    private NvdChangeTrackService nvdChangeTrackService;
    @Autowired
    private EpssRefreshService epssRefreshService;
    @Autowired
    private NvdVersionRangeBackfillService nvdVersionRangeBackfillService;
    @Autowired
    private ArticleSaveService articleSaveService;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private ArticleChangeRepository articleChangeRepository;
    @Autowired
    private SourceChangeCheckRepository sourceChangeCheckRepository;
    @Autowired
    private ArticleDetailQueryService articleDetailQueryService;
    @Autowired
    private ArticleQueryService articleQueryService;
    @Autowired
    private ArticleSummaryResultRecorder articleSummaryResultRecorder;
    @Autowired
    private TodayQueryService todayQueryService;
    @Autowired
    private ArticleSearchService articleSearchService;
    @Autowired
    private TransactionTemplate transactionTemplate;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private AdjustableClock clock;

    private Source nvdSource;

    @BeforeEach
    void clearAndSeedTrackedArticle() {
        reset(feedHttpClient);
        clock.setInstant(NOW);
        sourceChangeCheckRepository.deleteAll();
        articleChangeRepository.deleteAll();
        articleRepository.deleteAll();
        nvdSource = sourceRepository.findByCode(SourceCode.NVD).orElseThrow();
    }

    @Test
    void fillsAffectedVersionRangesOnceWithoutChangeHistory() {
        Long articleId = saveSummarizedNvdArticle(DESCRIPTION, "9.3", "4.0");
        when(feedHttpClient.fetch(startsWith(nvdSource.getFeedUrl()))).thenReturn(toNvdPage(
                toNvdCve(TRACKED_CVE_ID, "2026-11-24T00:00:00.000", "2026-11-28T10:00:00.000", "Analyzed",
                        "Visforms before 5.6.5 does not escape input placeholders.",
                        "9.3", "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:C/C:H/I:N/A:L", "CRITICAL", "CWE-89")));

        nvdVersionRangeBackfillService.backfillOnce();
        nvdVersionRangeBackfillService.backfillOnce();

        Article article = articleRepository.findById(articleId).orElseThrow();
        assertThat(article.getSourceFacts()).extracting(fact -> fact.label() + "=" + fact.value())
                .contains(SourceFactLabel.AFFECTED_VERSION_RANGE + "=< 5.6.5");
        // 점수 등 다른 값과 변경 이력은 그대로, 두 번째 호출은 요청하지 않음
        assertThat(article.getCvssScore()).isEqualByComparingTo("9.3");
        assertThat(articleChangeRepository.findAll()).isEmpty();
        assertThat(sourceChangeCheckRepository.findAll()).extracting(SourceChangeCheck::getCheckKind)
                .containsExactly(SourceChangeCheckKind.NVD_VERSION_RANGE);
        verify(feedHttpClient).fetch(startsWith(nvdSource.getFeedUrl()));
    }

    @Test
    void resumesVersionRangeBackfillFromFailedPage() {
        saveSummarizedNvdArticle(DESCRIPTION, "9.3", "4.0");
        // 2건 중 1쪽은 성공, 2쪽은 계속 실패 > 다음 실행은 2쪽부터
        byte[] firstPage = toNvdPageAt(0, 1, 2, toNvdCve(TRACKED_CVE_ID, "2026-11-24T00:00:00.000", "2026-11-28T10:00:00.000",
                "Analyzed", "Visforms before 5.6.5 does not escape input placeholders.",
                "9.3", "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:C/C:H/I:N/A:L", "CRITICAL", "CWE-89"));
        when(feedHttpClient.fetch(startsWith(nvdSource.getFeedUrl()))).thenReturn(firstPage)
                .thenThrow(new CustomException(ErrorCode.EXTERNAL_API_ERROR, "status=503"));
        nvdVersionRangeBackfillService.backfillOnce();

        reset(feedHttpClient);
        when(feedHttpClient.fetch(startsWith(nvdSource.getFeedUrl()))).thenReturn(toNvdPageAt(1, 1, 2,
                toNvdCve(LATE_CRITICAL_CVE_ID, "2026-11-26T00:00:00.000", "2026-11-28T11:00:00.000", "Analyzed",
                        "Example Gateway allows remote code execution.",
                        "9.8", "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H", "CRITICAL", "CWE-94")));
        nvdVersionRangeBackfillService.backfillOnce();

        verify(feedHttpClient).fetch(endsWith("&startIndex=1"));
        verify(feedHttpClient).fetch(anyString());
        assertThat(sourceChangeCheckRepository.findAll()).extracting(SourceChangeCheck::getStatus)
                .containsExactlyInAnyOrder(CollectStatus.FAILED, CollectStatus.SUCCESS);
    }

    @Test
    void firstRunBackfillsLegacyRowRequestsRefreshAndSavesLateCriticalCve() {
        Long articleId = saveSummarizedNvdArticle(DESCRIPTION, "9.3", "4.0");
        // 사실 값 도입 전에 수집한 예전 행 (운영 NVD 448건과 같은 모양): 사실 값·입력 해시 없음
        jdbcTemplate.update("update article set source_facts = null, summary_input_hash = null, cvss_version = '4.0' where id = ?",
                articleId);
        when(feedHttpClient.fetch(startsWith(nvdSource.getFeedUrl()))).thenReturn(toNvdPage(
                toNvdCve(TRACKED_CVE_ID, "2026-11-24T00:00:00.000", "2026-11-28T10:00:00.000", "Modified", CHANGED_DESCRIPTION,
                        "8.7", "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:N/A:N", "HIGH", "CWE-89"),
                toNvdCve(LATE_CRITICAL_CVE_ID, "2026-11-26T00:00:00.000", "2026-11-28T11:00:00.000", "Analyzed",
                        "Example Gateway allows unauthenticated remote code execution through request routing.",
                        "9.8", "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H", "CRITICAL", "CWE-94"),
                toNvdCve(OLD_CRITICAL_CVE_ID, "2019-01-02T00:00:00.000", "2026-11-28T12:00:00.000", "Modified",
                        "Old product allows remote code execution after rescoring by the vendor.",
                        "9.8", "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H", "CRITICAL", "CWE-94")));

        SourceChangeCheck check = nvdChangeTrackService.trackChanges().orElseThrow();

        // 첫 대조는 게시일 범위 (가장 오래된 NVD 기사 게시일 - 1일 ~ 지금)
        verify(feedHttpClient).fetch(startsWith(nvdSource.getFeedUrl() + "?pubStartDate=2026-11-23T00:00:00.000"));
        assertThat(check.getCheckKind()).isEqualTo(SourceChangeCheckKind.NVD_BACKFILL);
        assertThat(check.isSuccess()).isTrue();
        assertThat(check.getReadCount()).isEqualTo(3);
        assertThat(check.getChangedArticleCount()).isEqualTo(1);
        assertThat(check.getCreatedArticleCount()).isEqualTo(1);
        assertThat(check.getRefreshRequestedCount()).isEqualTo(1);

        Article tracked = articleRepository.findById(articleId).orElseThrow();
        assertThat(tracked.getCvssScore()).isEqualByComparingTo("8.7");
        assertThat(tracked.getCvssVersion()).isEqualTo("3.1");
        assertThat(tracked.getSourceFacts()).extracting(fact -> fact.label() + "=" + fact.value())
                .contains(SourceFactLabel.SEVERITY + "=HIGH", SourceFactLabel.WEAKNESS + "=CWE-89");
        // 해시 없는 예전 행: 같은 규칙으로 만든 제목이 다르면 설명이 바뀐 것 > 다시 요약 대기, 지금 브리핑 유지
        assertThat(tracked.getSummaryState().isRefreshPending()).isTrue();
        assertThat(tracked.getSummaryState().getOneLine()).isEqualTo(BRIEF.oneLine());
        assertThat(tracked.getTitle()).contains("5.6.5");

        // 이력: 점수·버전·설명은 화면 변경 (점수 열은 보이던 값), 벡터·심각도·CWE 는 첫 채우기
        assertThat(articleChangeRepository.findAll())
                .filteredOn(change -> change.getArticleId().equals(articleId))
                .extracting(ArticleChange::getChangeKind, ArticleChange::getPreviousValue, ArticleChange::getCurrentValue,
                        ArticleChange::isBackfill)
                .containsExactlyInAnyOrder(
                        tuple(ArticleChangeKind.CVSS_SCORE, "9.3", "8.7", false),
                        tuple(ArticleChangeKind.CVSS_VERSION, "4.0", "3.1", false),
                        tuple(ArticleChangeKind.DESCRIPTION, null, null, false),
                        tuple(ArticleChangeKind.CVSS_VECTOR, null, "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:N/A:N", true),
                        tuple(ArticleChangeKind.SEVERITY, null, "HIGH", true),
                        tuple(ArticleChangeKind.WEAKNESS, null, "CWE-89", true));

        // 게시 뒤 9.0 이상이 된 최근 CVE 는 새 기사, 오래된 CVE 의 재채점은 버림
        assertThat(articleRepository.findByCveId(LATE_CRITICAL_CVE_ID)).isPresent();
        assertThat(articleRepository.findByCveId(OLD_CRITICAL_CVE_ID)).isEmpty();

        // 상세: 바뀐 내용(첫 채우기 제외, 최근순) + 다시 쓰는 중, 목록 응답: 변경 시각
        ArticleDetailResponse detail = articleDetailQueryService.findArticleDetail(articleId);
        // 같은 감지 시각 안에서는 저장 순서 (사실 값 화면 순서 > 설명)
        assertThat(detail.changes()).extracting(change -> change.kind())
                .containsExactly(ArticleChangeKind.CVSS_SCORE, ArticleChangeKind.CVSS_VERSION, ArticleChangeKind.DESCRIPTION);
        assertThat(detail.changes()).allSatisfy(change -> assertThat(change.label()).isNotBlank());
        assertThat(detail.isBriefRefreshPending()).isTrue();
        assertThat(detail.brief()).isNotNull();
        assertThat(detail.article().sourceChangedAt()).isEqualTo(NOW);
    }

    @Test
    void nextRunUsesLastModifiedWindowAndIgnoresAlreadyAppliedModification() {
        Long articleId = saveSummarizedNvdArticle(DESCRIPTION, "9.3", "3.1");
        byte[] modifiedPage = toNvdPage(toNvdCve(TRACKED_CVE_ID, "2026-11-24T00:00:00.000", "2026-11-28T10:00:00.000",
                "Modified", DESCRIPTION, "9.8", "CVSS:3.1/AV:N", "CRITICAL", "CWE-89"));
        when(feedHttpClient.fetch(anyString())).thenReturn(modifiedPage);
        nvdChangeTrackService.trackChanges();
        long changeCountAfterFirstRun = articleChangeRepository.count();

        clock.setInstant(NOW.plus(Duration.ofHours(2)));
        SourceChangeCheck secondCheck = nvdChangeTrackService.trackChanges().orElseThrow();

        // 직전 범위 끝 - 1시간부터 마지막 수정일 범위
        verify(feedHttpClient).fetch(startsWith(nvdSource.getFeedUrl() + "?lastModStartDate=2026-11-29T02:00:00.000"));
        assertThat(secondCheck.getCheckKind()).isEqualTo(SourceChangeCheckKind.NVD_MODIFIED);
        assertThat(secondCheck.getChangedArticleCount()).isZero();
        assertThat(articleChangeRepository.count()).isEqualTo(changeCountAfterFirstRun);
        // 사실 값만 바뀜: 다시 요약하지 않음 (토큰 0)
        Article tracked = articleRepository.findById(articleId).orElseThrow();
        assertThat(tracked.getSummaryState().isRefreshPending()).isFalse();
        assertThat(tracked.getCvssScore()).isEqualByComparingTo("9.8");
    }

    @Test
    void rejectedCveLeavesListsAndAlertsButDetailStillOpens() {
        Long articleId = saveSummarizedNvdArticle(DESCRIPTION, "9.8", "3.1");
        jdbcTemplate.update("update article set urgent_notified_at = null where id = ?", articleId);
        when(feedHttpClient.fetch(anyString())).thenReturn(toNvdPage(toNvdCve(TRACKED_CVE_ID, "2026-11-24T00:00:00.000",
                "2026-11-28T10:00:00.000", "Rejected", "Rejected reason: This candidate was withdrawn by its CNA.",
                null, null, null, null)));

        SourceChangeCheck check = nvdChangeTrackService.trackChanges().orElseThrow();

        assertThat(check.getWithdrawnCount()).isEqualTo(1);
        Article withdrawn = articleRepository.findById(articleId).orElseThrow();
        assertThat(withdrawn.getSourceChangeState().isWithdrawn()).isTrue();
        assertThat(withdrawn.getUrgentNotifiedAt()).isNotNull();
        assertThat(articleQueryService.findArticles(new ArticleSearchCondition(null, null, null, null, null, null, null, 20))
                .items()).extracting(ArticleResponse::id).doesNotContain(articleId);
        assertThat(articleDetailQueryService.findArticleDetail(articleId).article().isWithdrawn()).isTrue();
        // 홈(긴급 칸·최신·주요)과 검색에서도 빠짐
        TodayResponse today = todayQueryService.findToday();
        assertThat(today.urgentItem()).isNull();
        assertThat(today.streamItems()).extracting(ArticleResponse::id).doesNotContain(articleId);
        assertThat(today.headlineItems()).extracting(ArticleResponse::id).doesNotContain(articleId);
        assertThat(articleSearchService.search(TRACKED_CVE_ID, 20).items()).extracting(ArticleResponse::id).doesNotContain(articleId);
    }

    @Test
    void refreshWaitsSettleTimeThenReplacesBriefAndRecordsRewrite() {
        Long articleId = saveSummarizedNvdArticle(DESCRIPTION, "9.8", "3.1");
        when(feedHttpClient.fetch(anyString())).thenReturn(toNvdPage(toNvdCve(TRACKED_CVE_ID, "2026-11-24T00:00:00.000",
                "2026-11-28T10:00:00.000", "Modified", CHANGED_DESCRIPTION, "9.8", "CVSS:3.1/AV:N", "CRITICAL", null)));
        nvdChangeTrackService.trackChanges();

        // 마지막 변경 6시간 전에는 대기열에 없음 > 지나면 들어옴
        assertThat(articleRepository.findSummaryRefreshTargets(
                NOW.minus(ArticleSummaryProcessService.SUMMARY_REFRESH_SETTLE_DURATION), Limit.of(10))).isEmpty();
        Instant settledAt = NOW.plus(ArticleSummaryProcessService.SUMMARY_REFRESH_SETTLE_DURATION);
        List<Article> refreshTargets = articleRepository.findSummaryRefreshTargets(
                settledAt.minus(ArticleSummaryProcessService.SUMMARY_REFRESH_SETTLE_DURATION), Limit.of(10));
        assertThat(refreshTargets).extracting(Article::getId).containsExactly(articleId);

        clock.setInstant(settledAt);
        ArticleBrief rewrittenBrief = new ArticleBrief("Visforms 5.6.5 이전 확장에서 SQL 주입이 가능해요.",
                "Visforms 확장의 reload 작업에 SQL 주입 취약점이 있어요.", null, List.of(), List.of());
        boolean isRecorded = articleSummaryResultRecorder.recordSuccess(articleId,
                refreshTargets.get(0).getSummaryState().getSourceText(), rewrittenBrief);

        assertThat(isRecorded).isTrue();
        Article rewritten = articleRepository.findById(articleId).orElseThrow();
        assertThat(rewritten.getSummaryState().getOneLine()).isEqualTo(rewrittenBrief.oneLine());
        assertThat(rewritten.getSummaryState().isRefreshPending()).isFalse();
        assertThat(rewritten.getSourceChangeState().getSourceChangedAt()).isEqualTo(settledAt);
        assertThat(articleChangeRepository.findByArticleIdAndIsBackfillFalseOrderByDetectedAtDescIdAsc(articleId, Limit.of(1)))
                .extracting(ArticleChange::getChangeKind).containsExactly(ArticleChangeKind.BRIEF_REWRITTEN);
    }

    @Test
    void failedRunKeepsWindowStartForNextTick() {
        saveSummarizedNvdArticle(DESCRIPTION, "9.8", "3.1");
        when(feedHttpClient.fetch(anyString())).thenThrow(new CustomException(ErrorCode.EXTERNAL_API_ERROR, "nvd 503"));

        SourceChangeCheck failedCheck = nvdChangeTrackService.trackChanges().orElseThrow();
        reset(feedHttpClient);
        when(feedHttpClient.fetch(anyString())).thenReturn(toNvdPage());
        clock.setInstant(NOW.plus(Duration.ofHours(2)));
        SourceChangeCheck nextCheck = nvdChangeTrackService.trackChanges().orElseThrow();

        assertThat(failedCheck.isSuccess()).isFalse();
        assertThat(failedCheck.getErrorCode()).isEqualTo(ErrorCode.EXTERNAL_API_ERROR.name());
        // 성공 기록이 없으니 다시 첫 대조 (같은 시작)
        assertThat(nextCheck.getCheckKind()).isEqualTo(SourceChangeCheckKind.NVD_BACKFILL);
        assertThat(nextCheck.getWindowStart()).isEqualTo(failedCheck.getWindowStart());
    }

    @Test
    void storesEpssScoresAndSkipsWithinRefreshInterval() {
        Long articleId = saveSummarizedNvdArticle(DESCRIPTION, "9.8", "3.1");
        when(feedHttpClient.fetch(startsWith("https://api.first.org/data/v1/epss?cve="))).thenReturn("""
                {"status":"OK","data":[{"cve":"%s","epss":"0.028610000","percentile":"0.874980000","date":"2026-11-28"}]}"""
                .formatted(TRACKED_CVE_ID).getBytes(UTF_8));

        SourceChangeCheck check = epssRefreshService.refreshScores().orElseThrow();
        clock.setInstant(NOW.plus(Duration.ofHours(1)));

        assertThat(check.getChangedArticleCount()).isEqualTo(1);
        assertThat(epssRefreshService.refreshScores()).isEmpty();
        ArticleDetailResponse detail = articleDetailQueryService.findArticleDetail(articleId);
        assertThat(detail.epss()).isNotNull();
        assertThat(detail.epss().score()).isEqualByComparingTo(new BigDecimal("0.02861"));
        assertThat(detail.epss().percentile()).isEqualByComparingTo(new BigDecimal("0.87498"));
        assertThat(detail.epss().sourceUrl()).startsWith("https://www.first.org/");
    }

    // 수집과 같은 경로로 NVD 기사 1건 저장 > 브리핑 반영 (DONE)
    private Long saveSummarizedNvdArticle(String description, String score, String version) {
        byte[] collectedPage = toNvdPage(toNvdCve(TRACKED_CVE_ID, "2026-11-24T00:00:00.000", "2026-11-24T00:00:00.000",
                "Received", description, score, "CVSS:" + version + "/AV:N", "CRITICAL", null));
        CollectedArticle collected = NvdResponseParser.parse(new ByteArrayInputStream(collectedPage)).articles().get(0);
        articleSaveService.saveOrMerge(nvdSource,
                ArticleNormalizer.normalize(collected, nvdSource, Instant.parse("2026-11-24T01:00:00Z")).orElseThrow(),
                Instant.parse("2026-11-24T01:00:00Z"));
        Long articleId = articleRepository.findByCveId(TRACKED_CVE_ID).orElseThrow().getId();
        transactionTemplate.executeWithoutResult(status ->
                articleRepository.findById(articleId).orElseThrow().getSummaryState().applyBrief(BRIEF));
        return articleId;
    }

    private static byte[] toNvdPageAt(int startIndex, int resultsPerPage, int totalResults, String cveJson) {
        return """
                {"resultsPerPage":%d,"startIndex":%d,"totalResults":%d,"vulnerabilities":[%s]}"""
                .formatted(resultsPerPage, startIndex, totalResults, cveJson).getBytes(UTF_8);
    }

    private static byte[] toNvdPage(String... cveJsons) {
        return """
                {"resultsPerPage":%d,"startIndex":0,"totalResults":%d,"vulnerabilities":[%s]}"""
                .formatted(cveJsons.length, cveJsons.length, String.join(",", cveJsons)).getBytes(UTF_8);
    }

    // 점수가 null 이면 metrics 없음, CWE 가 null 이면 weaknesses 없음 (NVD 실제 응답 모양)
    private static String toNvdCve(String cveId, String published, String lastModified, String vulnStatus,
                                   String description, String score, String vector, String severity, String weakness) {
        String metrics = score == null ? "{}" : """
                {"cvssMetricV31":[{"type":"Primary","cvssData":{"baseScore":%s,"vectorString":"%s","baseSeverity":"%s"}}]}"""
                .formatted(score, vector, severity);
        String weaknesses = weakness == null ? "[]" : """
                [{"description":[{"value":"%s"}]}]""".formatted(weakness);
        return """
                {"cve":{"id":"%s","published":"%s","lastModified":"%s","vulnStatus":"%s",
                 "descriptions":[{"lang":"en","value":"%s"}],"metrics":%s,"weaknesses":%s}}"""
                .formatted(cveId, published, lastModified, vulnStatus, description, metrics, weaknesses);
    }

    @TestConfiguration
    static class TestClockConfig {

        @Bean
        @Primary
        AdjustableClock adjustableClock() {
            return new AdjustableClock(NOW);
        }

        // 페이지 사이 6초를 실제로 기다리지 않음 (고정 시계라 매번 남은 시간이 6초로 잡힘)
        @Bean
        @Primary
        NvdRequestThrottle immediateNvdRequestThrottle(Clock clock) {
            return new NvdRequestThrottle(clock, duration -> { });
        }
    }

    /** 테스트가 시각을 옮기는 시계 */
    static final class AdjustableClock extends Clock {

        private Instant instant;

        AdjustableClock(Instant instant) {
            this.instant = instant;
        }

        void setInstant(Instant newInstant) {
            this.instant = newInstant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
