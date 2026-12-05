package kr.suhsaechan.secbrief.advisory.summary;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import org.junit.jupiter.api.Test;

/**
 * 투자 소식 금액 검증과 거부 로그 (#266): 만·억으로 바꾼 금액은 거부(검증은 그대로 엄격), 입력 표기 그대로면 통과,
 * 거부 로그는 단계·필드·사유·숫자를 품은 낱말만 (원문 없음), 조각은 정리·40자 제한
 */
class ArticleSummaryRejectionLogTextTest {

    private static final String TITLE = "Example Security raises $370 million in Series D funding";
    private static final String SOURCE_TEXT = "Example Security said it raised $370 million in a Series D round led by Example Ventures "
            + "to expand its cloud detection platform.";
    private static final String ONE_LINE = "Example Security가 시리즈 D 투자를 유치했어요.";
    private static final String CONVERTED_WHAT_HAPPENED = "Example Ventures가 이끈 라운드에서 3억 7천만 달러를 모았어요.";
    private static final String COPIED_WHAT_HAPPENED = "Example Ventures가 이끈 라운드에서 $370 million을 모았어요.";

    @Test
    void rejectsMoneyAmountConvertedIntoKoreanUnits() {
        ArticleSummaryValidation validation = validate(CONVERTED_WHAT_HAPPENED);

        assertThat(validation.isAccepted()).isFalse();
        assertThat(validation.problems()).containsExactly(new SummaryProblem(ArticleSummaryPrompt.WHAT_HAPPENED_FIELD,
                ArticleSummaryPolicy.REASON_NUMBER_NOT_IN_SOURCE, "3, 7"));
    }

    @Test
    void acceptsMoneyAmountCopiedInInputNotation() {
        assertThat(validate(COPIED_WHAT_HAPPENED).isClean()).isTrue();
    }

    @Test
    void numberRejectionLogShowsWordsHoldingTheNumbersWithoutSourceText() {
        ArticleBrief draft = toBrief(CONVERTED_WHAT_HAPPENED);

        List<String> logLines = ArticleSummaryRejectionLogText.toRejectionLogLines(
                ArticleSummaryRejectionLogText.FIRST_STAGE, draft, validate(CONVERTED_WHAT_HAPPENED));

        assertThat(logLines).containsExactly(
                "stage=first, field=whatHappened, reason=has number not in source, token=3억, 7천만");
        assertThat(String.join(" ", logLines)).doesNotContain("Example Ventures");
    }

    @Test
    void acceptedValidationHasNoRejectionLog() {
        assertThat(ArticleSummaryRejectionLogText.toRejectionLogLines(ArticleSummaryRejectionLogText.REPAIR_STAGE,
                toBrief(COPIED_WHAT_HAPPENED), validate(COPIED_WHAT_HAPPENED))).isEmpty();
    }

    @Test
    void otherReasonLogsSanitizedAndTruncatedFragment() {
        ArticleSummaryValidation validation = ArticleSummaryValidation.rejected("whatHappened copies source text",
                List.of(new SummaryProblem(ArticleSummaryPrompt.WHAT_HAPPENED_FIELD, ArticleSummaryPolicy.REASON_COPIES_SOURCE,
                        "line one\nline two\u0007 " + "x".repeat(60))));

        List<String> logLines = ArticleSummaryRejectionLogText.toRejectionLogLines(
                ArticleSummaryRejectionLogText.FIRST_STAGE, toBrief(COPIED_WHAT_HAPPENED), validation);

        String expectedFragment = ("line one line two? " + "x".repeat(60))
                .substring(0, ArticleSummaryRejectionLogText.MAXIMUM_LOGGED_FRAGMENT_LENGTH) + "...";
        assertThat(logLines).containsExactly(
                "stage=first, field=whatHappened, reason=copies source text, fragment=" + expectedFragment);
    }

    @Test
    void rejectedAttemptCarriesLogLinesOfBothDrafts() {
        ArticleBrief convertedDraft = toBrief(CONVERTED_WHAT_HAPPENED);
        ArticleSummarizer summarizer = new ArticleSummarizer() {
            @Override
            public ArticleSummaryOutcome summarize(ArticleSummaryRequest request) {
                return ArticleSummaryOutcome.succeeded(convertedDraft);
            }

            @Override
            public ArticleSummaryOutcome repair(ArticleSummaryRequest request, ArticleBrief rejectedDraft,
                                                List<SummaryProblem> problems) {
                return ArticleSummaryOutcome.succeeded(convertedDraft);
            }

            @Override
            public ArticleSummaryOutcome shortenOneLine(ArticleSummaryRequest request, ArticleBrief draft) {
                return ArticleSummaryOutcome.succeeded(draft);
            }

            @Override
            public String getProviderCode() {
                return "test";
            }

            @Override
            public boolean isAvailable() {
                return true;
            }
        };

        ArticleSummaryAttempt attempt = ArticleSummaryHarness.attempt(summarizer, new ArticleSummaryRequest(TITLE,
                        ArticleRegion.OVERSEAS,
                        ArticleKind.NEWS, SummaryWritingKind.NEWS_ARTICLE, SOURCE_TEXT),
                ArticleSummaryHarness.MAXIMUM_MODEL_CALLS_PER_ATTEMPT);

        assertThat(attempt.isAccepted()).isFalse();
        assertThat(attempt.rejectionLogLines()).containsExactly(
                "stage=first, field=whatHappened, reason=has number not in source, token=3억, 7천만",
                "stage=repair, field=whatHappened, reason=has number not in source, token=3억, 7천만");
    }

    private static ArticleSummaryValidation validate(String whatHappened) {
        return ArticleSummaryPolicy.validate(TITLE, SOURCE_TEXT, toBrief(whatHappened));
    }

    private static ArticleBrief toBrief(String whatHappened) {
        return new ArticleBrief(ONE_LINE, whatHappened, null, List.of(), List.of());
    }
}
