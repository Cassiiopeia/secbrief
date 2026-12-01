package kr.suhsaechan.secbrief.advisory.paper.summary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletion;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletionClient;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletionRequest;
import kr.suhsaechan.secbrief.advisory.ai.calllog.AiCallType;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperTrendInput.PaperTrendPaper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * 트렌드 단락 검증·고쳐 쓰기: 수치는 건수·요약에 있는 값만, 400자 이내, 해요체, 지난주 0편이면 비교 금지 (#213)
 * 걸리면 고쳐 쓰기 1회, 그래도 걸리면 empty
 */
class PaperTrendWriterTest {

    private static final List<PaperTrendPaper> PAPERS =
            List.of(new PaperTrendPaper("가상 탈옥 방어", "가상 방어가 성공률 30%를 낮췄어요.", "반복 공격에 약해요."));
    private static final PaperTrendInput INPUT = new PaperTrendInput("AI·LLM 보안", 7, 4, PAPERS);
    private static final PaperTrendInput FIRST_WEEK_INPUT = new PaperTrendInput("암호", 31, 0, PAPERS);

    private final StructuredCompletionClient structuredCompletionClient = mock(StructuredCompletionClient.class);
    private final PaperTrendWriter paperTrendWriter = new PaperTrendWriter(structuredCompletionClient);

    @Test
    void acceptsCountsAndNumbersFromSummaries() {
        assertThat(PaperTrendWriter.isAcceptable("이번 주 7편으로 지난주 4편보다 늘었고, 성공률을 30% 낮춘 방어 연구가 나왔어요.", INPUT))
                .isTrue();
    }

    @Test
    void rejectsInventedNumberOrTooLongParagraph() {
        assertThat(PaperTrendWriter.isAcceptable("방어 연구가 12편 나왔어요.", INPUT)).isFalse();
        assertThat(PaperTrendWriter.isAcceptable("가".repeat(PaperTrendWriter.MAXIMUM_TREND_LENGTH) + "요.", INPUT)).isFalse();
    }

    @Test
    void rejectsMemoStyleParagraph() {
        // 운영 예 (#213): "~나뉘었음" 개조식
        String memoStyleTrend = "이번 주 암호 분야 31편의 논문은 격자 기반 서명과 영지식 증명으로 나뉘었음.";

        assertThat(PaperTrendWriter.findProblems(memoStyleTrend, FIRST_WEEK_INPUT)).singleElement().asString()
                .startsWith("trend must end every sentence in Korean 해요체");
        assertThat(PaperTrendWriter.isAcceptable("암호 분야 31편은 격자 기반 서명 연구가 많았어요. 영지식 증명도 눈에 띄었어요.",
                FIRST_WEEK_INPUT)).isTrue();
    }

    @Test
    void rejectsComparisonOnlyWhenLastWeekHadNoPapers() {
        assertThat(PaperTrendWriter.findProblems("이번 주 31편(+31)으로 늘었어요.", FIRST_WEEK_INPUT))
                .contains("last week had no papers, remove every comparison with last week");
        assertThat(PaperTrendWriter.hasStyleProblem("31편이 나왔어요. 전주 대비 비교 가능한 데이터는 없어요.", 0)).isTrue();
        assertThat(PaperTrendWriter.hasStyleProblem("지난주 4편보다 늘었어요.", 4)).isFalse();
        assertThat(PaperTrendWriter.hasStyleProblem("C++17 메모리 안전 연구가 많았어요.", 0)).isFalse();
    }

    @Test
    void repairsOnceAndReturnsPoliteParagraphWithoutLastWeekCountForFirstWeek() {
        given(structuredCompletionClient.requestCompletion(any())).willReturn(
                completion("암호 분야 31편은 격자 서명 연구로 나뉘었음."),
                completion("암호 분야 31편은 격자 서명 연구가 많았어요."));

        assertThat(paperTrendWriter.write(FIRST_WEEK_INPUT)).contains("암호 분야 31편은 격자 서명 연구가 많았어요.");

        ArgumentCaptor<StructuredCompletionRequest> requestCaptor = ArgumentCaptor.forClass(StructuredCompletionRequest.class);
        verify(structuredCompletionClient, times(2)).requestCompletion(requestCaptor.capture());
        List<StructuredCompletionRequest> requests = requestCaptor.getAllValues();
        assertThat(requests).extracting(StructuredCompletionRequest::callType)
                .containsExactly(AiCallType.PAPER_TREND, AiCallType.PAPER_TREND_REPAIR);
        assertThat(requests.get(0).userMessage()).doesNotContain("previousWeekCount");
        assertThat(requests.get(1).userMessage()).contains("previousDraft", "해요체");
    }

    @Test
    void returnsEmptyWhenRepairStillBreaksRules() {
        given(structuredCompletionClient.requestCompletion(any())).willReturn(completion("격자 서명 연구가 많았음."));

        assertThat(paperTrendWriter.write(FIRST_WEEK_INPUT)).isEmpty();
        verify(structuredCompletionClient, times(2)).requestCompletion(any());
    }

    private static StructuredCompletion completion(String trend) {
        return new StructuredCompletion("{\"trend\":\"" + trend + "\"}", false, false, null);
    }
}
