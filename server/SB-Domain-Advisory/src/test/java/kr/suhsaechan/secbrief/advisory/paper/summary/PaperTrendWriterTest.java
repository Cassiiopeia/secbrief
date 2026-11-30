package kr.suhsaechan.secbrief.advisory.paper.summary;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperTrendInput.PaperTrendPaper;
import org.junit.jupiter.api.Test;

/**
 * 트렌드 단락 검증: 수치는 건수·요약에 있는 값만, 400자 이내
 */
class PaperTrendWriterTest {

    private static final PaperTrendInput INPUT = new PaperTrendInput("AI·LLM 보안", 7, 4,
            List.of(new PaperTrendPaper("가상 탈옥 방어", "가상 방어가 성공률 30%를 낮춤", "반복 공격에 약함")));

    @Test
    void acceptsCountsAndNumbersFromSummaries() {
        assertThat(PaperTrendWriter.isAcceptable("이번 주 7편으로 지난주 4편보다 늘었고, 성공률을 30% 낮춘 방어 연구가 나왔음", INPUT))
                .isTrue();
    }

    @Test
    void rejectsInventedNumberOrTooLongParagraph() {
        assertThat(PaperTrendWriter.isAcceptable("방어 연구가 12편 나왔음", INPUT)).isFalse();
        assertThat(PaperTrendWriter.isAcceptable("가".repeat(PaperTrendWriter.MAXIMUM_TREND_LENGTH + 1), INPUT)).isFalse();
    }
}
