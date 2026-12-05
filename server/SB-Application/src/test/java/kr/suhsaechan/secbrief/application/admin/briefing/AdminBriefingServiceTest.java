package kr.suhsaechan.secbrief.application.admin.briefing;

import static kr.suhsaechan.secbrief.advisory.support.SourceFixtures.createSource;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.ArticleSummaryState;
import kr.suhsaechan.secbrief.advisory.policy.ArticleDraft;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetchResult;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetcher;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummaryUsageBoard;
import kr.suhsaechan.secbrief.application.ai.AiBudgetGuard;
import kr.suhsaechan.secbrief.application.admin.briefing.quality.AdminBriefingQualityService;
import kr.suhsaechan.secbrief.application.summary.ArticleSummaryResultRecorder;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 관리자 다시 요약: 실패 기사만, 다시 받는 출처만, 다시 받은 입력으로 대기 (AI 를 부르지 않음), 못 받으면 그대로
 */
class AdminBriefingServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");
    private static final String REFETCHED_SOURCE_TEXT = "Example Corp fixed a flaw in Example Router 4.8.2.";

    private final ArticleRepository articleRepository = mock(ArticleRepository.class);
    private final SourceTextRefetcher sourceTextRefetcher = mock(SourceTextRefetcher.class);
    private final ArticleSummaryResultRecorder recorder = mock(ArticleSummaryResultRecorder.class);
    private final AdminBriefingService adminBriefingService = new AdminBriefingService(
            mock(AdminBriefingQueryRepository.class), articleRepository, sourceTextRefetcher, recorder,
            mock(SystemConfigService.class), mock(AiBudgetGuard.class), new ArticleSummaryUsageBoard(),
            mock(AdminBriefingQualityService.class),
            Clock.fixed(NOW, ZoneOffset.UTC),
            false, 5, 20, 3_600_000L);

    @Test
    void requeuesFailedArticleWithRefetchedSourceText() {
        Article article = createFailedArticle(10L, SourceCode.BLEEPING_COMPUTER);
        when(articleRepository.findById(10L)).thenReturn(Optional.of(article));
        when(sourceTextRefetcher.refetch(any())).thenReturn(SourceTextRefetchResult.recovered(REFETCHED_SOURCE_TEXT));
        when(recorder.requeueWithSourceText(10L, REFETCHED_SOURCE_TEXT)).thenReturn(true);

        assertThat(adminBriefingService.requestResummary(10L)).isEqualTo(article.getTitle());
        verify(recorder).requeueWithSourceText(10L, REFETCHED_SOURCE_TEXT);
    }

    @Test
    void rejectsSourceThatDoesNotRefetch() {
        when(articleRepository.findById(11L)).thenReturn(Optional.of(createFailedArticle(11L, SourceCode.THE_HACKER_NEWS)));

        assertErrorCode(11L, ErrorCode.ARTICLE_SOURCE_TEXT_REFETCH_NOT_SUPPORTED);
        verifyNoInteractions(sourceTextRefetcher, recorder);
    }

    @Test
    void keepsArticleWhenSourceTextIsNotRecovered() {
        when(articleRepository.findById(12L)).thenReturn(Optional.of(createFailedArticle(12L, SourceCode.BLEEPING_COMPUTER)));
        when(sourceTextRefetcher.refetch(any())).thenReturn(SourceTextRefetchResult.notFound("content not found"));

        assertErrorCode(12L, ErrorCode.ARTICLE_SOURCE_TEXT_NOT_RECOVERED);
        verify(recorder, never()).requeueWithSourceText(anyLong(), any());
    }

    @Test
    void rejectsPendingArticleAndMissingArticle() {
        Article pendingArticle = createArticle(13L, SourceCode.BLEEPING_COMPUTER, "Example summary input text for pending.");
        when(articleRepository.findById(13L)).thenReturn(Optional.of(pendingArticle));
        when(articleRepository.findById(14L)).thenReturn(Optional.empty());

        assertErrorCode(13L, ErrorCode.ARTICLE_RESUMMARY_NOT_ALLOWED);
        assertErrorCode(14L, ErrorCode.RESOURCE_NOT_FOUND);
        verifyNoInteractions(sourceTextRefetcher);
    }

    private void assertErrorCode(long articleId, ErrorCode expectedErrorCode) {
        assertThatThrownBy(() -> adminBriefingService.requestResummary(articleId))
                .isInstanceOfSatisfying(CustomException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(expectedErrorCode));
    }

    // 요약 입력이 있는 기사 > 시도 3번 실패 (FAILED)
    private static Article createFailedArticle(Long id, String sourceCode) {
        Article article = createArticle(id, sourceCode, "Example summary input text that failed validation.");
        for (int attempt = 0; attempt < ArticleSummaryState.MAXIMUM_ATTEMPT_COUNT; attempt++) {
            article.getSummaryState().recordFailure("refused");
        }
        return article;
    }

    private static Article createArticle(Long id, String sourceCode, String sourceText) {
        Article article = Article.create(
                createSource(sourceCode, ArticleKind.NEWS, ArticleRegion.OVERSEAS, FeedFormat.RSS, null),
                new ArticleDraft(ArticleKind.NEWS, ArticleRegion.OVERSEAS, "Example Router flaw " + id,
                        "https://example.test/news/" + id, "Example", NOW, false, null, null, null, false, false,
                        null, sourceText, List.of()),
                NOW);
        ReflectionTestUtils.setField(article, "id", id);
        return article;
    }
}
