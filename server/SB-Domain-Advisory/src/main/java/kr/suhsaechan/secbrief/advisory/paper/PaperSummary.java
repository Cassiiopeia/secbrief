package kr.suhsaechan.secbrief.advisory.paper;

import java.util.List;

/**
 * AI 가 쓴 논문 요약 (paper.summary_json): 한 줄, 핵심 3개(무엇을·어떻게·결과), 키워드
 * 초록에 있는 수치만 씀 (PaperSummaryPolicy 가 검증)
 */
public record PaperSummary(String oneLine, String problem, String approach, String result, List<String> keywords) {

    public PaperSummary {
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
    }
}
