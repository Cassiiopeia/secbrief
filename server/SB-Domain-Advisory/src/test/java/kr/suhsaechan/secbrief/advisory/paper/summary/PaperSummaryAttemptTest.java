package kr.suhsaechan.secbrief.advisory.paper.summary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummary;
import org.junit.jupiter.api.Test;

/**
 * 요약 시도 1회: 통과면 호출 1번, 걸리면 고쳐 쓰기 1번(호출 2번), 하루 상한이 1번만 남으면 고쳐 쓰지 않음, 수치 문제 표시
 */
class PaperSummaryAttemptTest {

    private static final PaperSummaryRequest REQUEST = new PaperSummaryRequest("Toy Paper", "Invented Venue", List.of(),
            "An invented abstract about a toy system that reports 12 imaginary findings in a pretend evaluation setting.",
            List.of(new PaperTopicChoice("OTHER", "other")));
    private static final PaperSummaryDraft VALID_DRAFT = new PaperSummaryDraft("가상 논문",
            new PaperSummary("가상 시스템에서 발견 12건을 보고했어요.", "문제가 있어요.", "방법을 바꿨어요.", "결과를 얻었어요.", List.of()), "OTHER");
    private static final PaperSummaryDraft INVENTED_NUMBER_DRAFT = new PaperSummaryDraft("가상 논문",
            new PaperSummary("가상 시스템에서 발견 77건을 보고했어요.", "문제가 있어요.", "방법을 바꿨어요.", "결과를 얻었어요.", List.of()), "OTHER");

    private final PaperSummarizer summarizer = mock(PaperSummarizer.class);

    @Test
    void acceptsFirstDraftWithOneCall() {
        given(summarizer.summarize(REQUEST)).willReturn(PaperSummaryOutcome.succeeded(VALID_DRAFT));

        PaperSummaryAttempt attempt = PaperSummaryAttempt.attempt(summarizer, REQUEST, 10);

        assertThat(attempt.isAccepted()).isTrue();
        assertThat(attempt.modelCallCount()).isEqualTo(1);
        verify(summarizer, never()).repair(any(), any(), any());
    }

    @Test
    void repairsOnceAndAcceptsRepairedDraft() {
        given(summarizer.summarize(REQUEST)).willReturn(PaperSummaryOutcome.succeeded(INVENTED_NUMBER_DRAFT));
        given(summarizer.repair(any(), any(), any())).willReturn(PaperSummaryOutcome.succeeded(VALID_DRAFT));

        PaperSummaryAttempt attempt = PaperSummaryAttempt.attempt(summarizer, REQUEST, 10);

        assertThat(attempt.acceptedDraft()).isEqualTo(VALID_DRAFT);
        assertThat(attempt.modelCallCount()).isEqualTo(2);
    }

    @Test
    void failsWithUnsupportedNumberWhenRepairStillInventsAndSkipsRepairAtDailyLimit() {
        given(summarizer.summarize(REQUEST)).willReturn(PaperSummaryOutcome.succeeded(INVENTED_NUMBER_DRAFT));
        given(summarizer.repair(any(), any(), any())).willReturn(PaperSummaryOutcome.succeeded(INVENTED_NUMBER_DRAFT));

        PaperSummaryAttempt repairedAttempt = PaperSummaryAttempt.attempt(summarizer, REQUEST, 10);
        PaperSummaryAttempt limitedAttempt = PaperSummaryAttempt.attempt(summarizer, REQUEST, 1);

        assertThat(repairedAttempt.isAccepted()).isFalse();
        assertThat(repairedAttempt.hasUnsupportedNumber()).isTrue();
        assertThat(repairedAttempt.failureReason()).isEqualTo("number 77 is not in the abstract or title");
        assertThat(limitedAttempt.modelCallCount()).isEqualTo(1);
    }

    @Test
    void passesProviderFailureReason() {
        given(summarizer.summarize(REQUEST)).willReturn(PaperSummaryOutcome.failed("truncated"));

        PaperSummaryAttempt attempt = PaperSummaryAttempt.attempt(summarizer, REQUEST, 10);

        assertThat(attempt.failureReason()).isEqualTo("truncated");
        assertThat(attempt.hasUnsupportedNumber()).isFalse();
    }
}
