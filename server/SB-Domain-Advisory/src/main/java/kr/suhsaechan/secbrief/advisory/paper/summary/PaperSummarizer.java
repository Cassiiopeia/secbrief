package kr.suhsaechan.secbrief.advisory.paper.summary;

import java.util.List;

/**
 * 논문 초록 요약 규약: 작성 1회, 검증에 걸린 초안 고쳐 쓰기 1회 (예외는 제공자 호출 실패뿐)
 */
public interface PaperSummarizer {

    String getProviderCode();

    boolean isAvailable();

    PaperSummaryOutcome summarize(PaperSummaryRequest request);

    PaperSummaryOutcome repair(PaperSummaryRequest request, PaperSummaryDraft rejectedDraft, List<String> problems);
}
