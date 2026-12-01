package kr.suhsaechan.secbrief.advisory.paper.summary;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummary;
import org.junit.jupiter.api.Test;

/**
 * 논문 요약 검증: 초록·제목에 있는 수치만 통과(45 = 45.0, 쉼표 무시, 단위 없는 한 자리 개수는 검사 안 함), 빈 값, 길이, 해요체, 모르는 분야
 */
class PaperSummaryPolicyTest {

    private static final String INVENTED_ABSTRACT = "Our imaginary filter blocks 45.0% of toy attacks and processes 1,200 "
            + "fake requests per second on a pretend server.";
    private static final List<PaperTopicChoice> TOPIC_CHOICES = List.of(new PaperTopicChoice("AI_SECURITY", "ai"),
            new PaperTopicChoice("OTHER", "other"));
    private static final PaperSummaryRequest REQUEST = new PaperSummaryRequest("Imaginary Filter 2", "Invented Venue",
            List.of(), INVENTED_ABSTRACT, TOPIC_CHOICES);

    @Test
    void acceptsNumbersThatAppearInAbstractOrTitle() {
        PaperSummaryDraft draft = draft("가상 필터가 공격 45%를 막아요.", "초당 1200건을 처리했어요.", "필터 2는 2가지 단계로 걸러요.", "AI_SECURITY");

        assertThat(PaperSummaryPolicy.findProblems(draft, REQUEST)).isEmpty();
    }

    @Test
    void rejectsInventedNumbersIncludingSingleDigitWithUnit() {
        PaperSummaryDraft draft = draft("가상 필터가 공격 87%를 막아요.", "처리 속도가 3배 빨라졌어요.", "단계를 나눴어요.", "AI_SECURITY");

        assertThat(PaperSummaryPolicy.findProblems(draft, REQUEST))
                .contains("number 87 is not in the abstract or title", "number 3 is not in the abstract or title");
    }

    @Test
    void rejectsEmptyFieldsAndUnknownTopic() {
        PaperSummaryDraft emptyDraft = new PaperSummaryDraft(null, new PaperSummary(null, "문제", null, "결과", List.of()),
                "AI_SECURITY");
        PaperSummaryDraft unknownTopicDraft = draft("가상 필터를 제안해요.", "가상 결과가 나왔어요.", "가상 방법을 써요.", "NOT_A_TOPIC");

        assertThat(PaperSummaryPolicy.findProblems(emptyDraft, REQUEST))
                .containsExactly("translatedTitle is empty", "oneLine is empty", "problem, approach and result must all be written");
        assertThat(PaperSummaryPolicy.findProblems(unknownTopicDraft, REQUEST))
                .containsExactly("topicCode must be one of the topic choices");
    }

    @Test
    void rejectsTooLongOneLine() {
        PaperSummaryDraft draft = draft("가".repeat(PaperSummaryPrompt.MAXIMUM_ONE_LINE_LENGTH) + "요.", "결과가 나왔어요.", "방법을 바꿨어요.", "OTHER");

        assertThat(PaperSummaryPolicy.findProblems(draft, REQUEST)).containsExactly("oneLine must be at most 90 characters");
    }

    @Test
    void rejectsMemoStyleEndingsAndNamesTheSentenceToRewrite() {
        // 운영 예 (#213): "~가능하게 함" 개조식 한 줄
        PaperSummaryDraft draft = draft("구조화된 서브샘플링으로 기법을 그래프 학습에 적용 가능하게 함", "결과가 나왔음",
                "방법을 바꿨어요.", "OTHER");

        assertThat(PaperSummaryPolicy.findProblems(draft, REQUEST)).containsExactly(
                "oneLine must end every sentence in Korean 해요체 \"~요.\", rewrite: 구조화된 서브샘플링으로 기법을 그래프 학습에 적용 가능하게 함",
                "result must end every sentence in Korean 해요체 \"~요.\", rewrite: 결과가 나왔음");
    }

    @Test
    void checksEverySentenceButNotTitleOrKeywords() {
        PaperSummaryDraft draft = draft("가상 필터를 제안해요.", "첫 결과가 나왔어요. 둘째 결과도 확인함.", "방법을 바꿨어요.", "OTHER");

        assertThat(PaperSummaryPolicy.findProblems(draft, REQUEST)).singleElement().asString()
                .startsWith("result must end every sentence").endsWith("둘째 결과도 확인함.");
    }

    private static PaperSummaryDraft draft(String oneLine, String result, String approach, String topicCode) {
        return new PaperSummaryDraft("가상 필터 연구", new PaperSummary(oneLine, "가상 문제가 있어요.", approach, result, List.of("필터")),
                topicCode);
    }
}
