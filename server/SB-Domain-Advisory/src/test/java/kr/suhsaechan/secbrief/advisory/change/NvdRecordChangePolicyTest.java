package kr.suhsaechan.secbrief.advisory.change;

import static kr.suhsaechan.secbrief.advisory.support.SourceFixtures.createSource;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.collector.NvdCveRecord;
import kr.suhsaechan.secbrief.advisory.collector.NvdResponseParser;
import kr.suhsaechan.secbrief.advisory.constant.AiStatus;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.constant.SummaryStatus;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactLabel;
import kr.suhsaechan.secbrief.advisory.policy.ArticleDraft;
import kr.suhsaechan.secbrief.advisory.policy.ArticleNormalizer;
import kr.suhsaechan.secbrief.advisory.summary.ArticleBrief;
import org.junit.jupiter.api.Test;

/**
 * NVD 기사 <-> NVD 지금 값: 사실 값은 규칙으로 바꾸고 이력, 설명이 바뀐 때만 다시 요약 (브리핑 유지), 공백만 바뀌면 건너뜀,
 * 점수가 없으면 기존 점수 유지, 철회면 알림 처리 표시·다시 요약 해제 (실측 사례: Visforms 5.6.4 > 5.6.5, 9.3 > 8.7)
 */
class NvdRecordChangePolicyTest {

    private static final Instant PUBLISHED_AT = Instant.parse("2026-11-24T00:00:00Z");
    private static final Instant COLLECTED_AT = Instant.parse("2026-11-24T01:00:00Z");
    private static final Instant DETECTED_AT = Instant.parse("2026-11-25T03:00:00Z");
    private static final String CVE_ID = "CVE-2026-129402";
    private static final String DESCRIPTION = "Unauthenticated SQL injection in reload task in Visforms extension "
            + "1.0.0-5.6.4, 6.0.0-6.2.1 - Input placeholders in SQL field definitions are not escaped.";
    private static final String CHANGED_DESCRIPTION = "Unauthenticated SQL injection in reload task in Visforms extension "
            + "1.0.0-5.6.5, 6.0.0-6.2.2 - Input placeholders in SQL field definitions are not escaped.";
    private static final ArticleBrief BRIEF = new ArticleBrief("Visforms 확장에서 SQL 주입이 가능해요.",
            "Visforms 확장의 reload 작업에 SQL 주입 취약점이 있어요.", null, List.of(), List.of());

    private final Source nvdSource =
            createSource(SourceCode.NVD, ArticleKind.VULNERABILITY, ArticleRegion.OVERSEAS, FeedFormat.NVD_API, null);

    @Test
    void replacesChangedFactsByRuleAndKeepsBriefWhenDescriptionIsSame() {
        Article article = createSummarizedArticle(DESCRIPTION, "9.3", "4.0", List.of(
                new SourceFact(SourceFactLabel.CVSS_VECTOR, "CVSS:4.0/AV:N"), new SourceFact(SourceFactLabel.SEVERITY, "CRITICAL")));
        NvdCveRecord record = createRecord(DESCRIPTION, "8.7", "3.1", List.of(
                new SourceFact(SourceFactLabel.CVSS_VECTOR, "CVSS:3.1/AV:N"), new SourceFact(SourceFactLabel.SEVERITY, "HIGH"),
                new SourceFact(SourceFactLabel.WEAKNESS, "CWE-89")), "Analyzed");

        NvdRecordRefresh refresh = plan(article, record);
        boolean isRefreshRequested = article.applyNvdRecordRefresh(refresh, record.lastModifiedAt(), DETECTED_AT);

        assertThat(refresh.visibleChanges())
                .extracting(ArticleValueChange::kind, ArticleValueChange::previousValue, ArticleValueChange::currentValue)
                .containsExactly(
                        tuple(ArticleChangeKind.CVSS_SCORE, "9.3", "8.7"),
                        tuple(ArticleChangeKind.CVSS_VERSION, "4.0", "3.1"),
                        tuple(ArticleChangeKind.CVSS_VECTOR, "CVSS:4.0/AV:N", "CVSS:3.1/AV:N"),
                        tuple(ArticleChangeKind.SEVERITY, "CRITICAL", "HIGH"),
                        tuple(ArticleChangeKind.WEAKNESS, null, "CWE-89"));
        assertThat(refresh.isFactOnlyChange()).isTrue();
        assertThat(isRefreshRequested).isFalse();
        assertThat(article.getCvssScore()).isEqualByComparingTo("8.7");
        assertThat(article.getCvssVersion()).isEqualTo("3.1");
        assertThat(article.getSourceFacts()).extracting(SourceFact::label, SourceFact::value)
                .contains(tuple(SourceFactLabel.SEVERITY, "HIGH"), tuple(SourceFactLabel.WEAKNESS, "CWE-89"));
        // 긴급 표시는 점수가 내려가도 그대로 (이미 알렸고 흔들리지 않게)
        assertThat(article.isUrgent()).isTrue();
        assertThat(article.getSummaryState().isRefreshPending()).isFalse();
        assertThat(article.getSummaryState().getOneLine()).isEqualTo(BRIEF.oneLine());
        assertThat(article.getSourceChangeState().getSourceChangedAt()).isEqualTo(DETECTED_AT);
        assertThat(article.getSourceChangeState().getSourceModifiedAt()).isEqualTo(record.lastModifiedAt());
    }

    @Test
    void requestsRefreshKeepingBriefAndRetitlesWhenDescriptionChanges() {
        Article article = createSummarizedArticle(DESCRIPTION, "9.8", "3.1", List.of());
        NvdCveRecord record = createRecord(CHANGED_DESCRIPTION, "9.8", "3.1", List.of(), "Modified");

        NvdRecordRefresh refresh = plan(article, record);
        boolean isRefreshRequested = article.applyNvdRecordRefresh(refresh, record.lastModifiedAt(), DETECTED_AT);

        assertThat(refresh.visibleChanges()).extracting(ArticleValueChange::kind)
                .containsExactly(ArticleChangeKind.DESCRIPTION);
        assertThat(isRefreshRequested).isTrue();
        // 지금 브리핑은 그대로, 새 입력으로 다시 쓰기 대기 (상태 DONE 유지: 이전 서버·앱은 이전 브리핑)
        assertThat(article.getSummaryState().getStatus()).isEqualTo(SummaryStatus.DONE);
        assertThat(article.getSummaryState().getOneLine()).isEqualTo(BRIEF.oneLine());
        assertThat(article.getSummaryState().isRefreshPending()).isTrue();
        assertThat(article.getSummaryState().getSourceText()).contains("5.6.5");
        // 제목 속 버전도 원문을 따라감 > AI 제목 분석 다시
        assertThat(article.getTitle()).isEqualTo(NvdResponseParser.toTitle(CVE_ID, CHANGED_DESCRIPTION));
        assertThat(article.getAiAnalysisState().getStatus()).isEqualTo(AiStatus.PENDING);
    }

    @Test
    void skipsRefreshWhenOnlyWhitespaceChanges() {
        Article article = createSummarizedArticle(DESCRIPTION, "9.8", "3.1", List.of());
        NvdCveRecord record = createRecord(DESCRIPTION.replace(" - ", "\n -  "), "9.8", "3.1", List.of(), "Modified");

        NvdRecordRefresh refresh = plan(article, record);
        boolean isRefreshRequested = article.applyNvdRecordRefresh(refresh, record.lastModifiedAt(), DETECTED_AT);

        assertThat(refresh.hasAnyChange()).isFalse();
        assertThat(isRefreshRequested).isFalse();
        assertThat(article.getSummaryState().isRefreshPending()).isFalse();
        assertThat(article.getSourceChangeState().getSourceChangedAt()).isNull();
    }

    @Test
    void keepsExistingScoreWhenNvdGivesNoScore() {
        Article article = createSummarizedArticle(DESCRIPTION, "9.8", "3.1", List.of());
        NvdCveRecord record = createRecord(DESCRIPTION, null, null, List.of(), "Deferred");

        article.applyNvdRecordRefresh(plan(article, record), record.lastModifiedAt(), DETECTED_AT);

        assertThat(article.getCvssScore()).isEqualByComparingTo("9.8");
        assertThat(article.getSourceFacts()).extracting(SourceFact::label).contains(SourceFactLabel.CVSS_SCORE);
    }

    @Test
    void marksWithdrawnAndStopsAlertAndRefreshWhenRejected() {
        Article article = createSummarizedArticle(DESCRIPTION, "9.8", "3.1", List.of());
        article.applyNvdRecordRefresh(plan(article, createRecord(CHANGED_DESCRIPTION, "9.8", "3.1", List.of(), "Modified")),
                Instant.parse("2026-11-25T00:00:00Z"), DETECTED_AT);
        NvdCveRecord rejected = createRecord("Rejected reason: This CVE ID has been rejected or withdrawn by its CNA.",
                null, null, List.of(), NvdCveRecord.REJECTED_STATUS);

        NvdRecordRefresh refresh = plan(article, rejected);
        article.applyNvdRecordRefresh(refresh, rejected.lastModifiedAt(), DETECTED_AT.plusSeconds(60));

        assertThat(refresh.visibleChanges()).extracting(ArticleValueChange::kind).containsExactly(ArticleChangeKind.WITHDRAWN);
        assertThat(article.getSourceChangeState().isWithdrawn()).isTrue();
        assertThat(article.getUrgentNotifiedAt()).isNotNull();
        assertThat(article.getSummaryState().isRefreshPending()).isFalse();
        assertThat(article.getSummaryState().getOneLine()).isEqualTo(BRIEF.oneLine());
        // 철회 사유 글로 제목을 바꾸지 않음
        assertThat(article.getTitle()).isEqualTo(NvdResponseParser.toTitle(CVE_ID, CHANGED_DESCRIPTION));
    }

    @Test
    void restartsSummaryInsteadOfRefreshWhenThereIsNoBriefYet() {
        Article article = createArticle(DESCRIPTION, "9.8", "3.1", List.of());
        NvdCveRecord record = createRecord(CHANGED_DESCRIPTION, "9.8", "3.1", List.of(), "Modified");

        boolean isRefreshRequested = article.applyNvdRecordRefresh(plan(article, record), record.lastModifiedAt(), DETECTED_AT);

        assertThat(isRefreshRequested).isTrue();
        assertThat(article.getSummaryState().getStatus()).isEqualTo(SummaryStatus.PENDING);
        assertThat(article.getSummaryState().isRefreshPending()).isFalse();
        assertThat(article.getSummaryState().getSourceText()).contains("5.6.5");
    }

    private NvdRecordRefresh plan(Article article, NvdCveRecord record) {
        ArticleDraft recordDraft = ArticleNormalizer.normalize(NvdResponseParser.toCollectedArticle(record), nvdSource,
                DETECTED_AT).orElseThrow();
        return NvdRecordChangePolicy.plan(article, recordDraft, record);
    }

    private Article createSummarizedArticle(String description, String score, String version, List<SourceFact> extraFacts) {
        Article article = createArticle(description, score, version, extraFacts);
        article.getSummaryState().applyBrief(BRIEF);
        return article;
    }

    private Article createArticle(String description, String score, String version, List<SourceFact> extraFacts) {
        NvdCveRecord record = createRecord(description, score, version, extraFacts, "Received");
        ArticleDraft draft = ArticleNormalizer.normalize(NvdResponseParser.toCollectedArticle(record), nvdSource,
                COLLECTED_AT).orElseThrow();
        return Article.create(nvdSource, draft, COLLECTED_AT);
    }

    // 점수가 있으면 점수·버전 사실 값을 앞에 붙임 (NvdResponseParser 와 같은 순서)
    private static NvdCveRecord createRecord(String description, String score, String version,
                                             List<SourceFact> extraFacts, String vulnStatus) {
        List<SourceFact> facts = new ArrayList<>();
        if (score != null) {
            facts.add(new SourceFact(SourceFactLabel.CVSS_SCORE, score));
            facts.add(new SourceFact(SourceFactLabel.CVSS_VERSION, version));
        }
        facts.addAll(extraFacts);
        return new NvdCveRecord(CVE_ID, PUBLISHED_AT, DETECTED_AT.minusSeconds(3600), vulnStatus, description,
                score == null ? null : new BigDecimal(score), version, facts);
    }
}
