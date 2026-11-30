package kr.suhsaechan.secbrief.advisory.paper.summary;

import kr.suhsaechan.secbrief.advisory.paper.PaperSummary;

/**
 * AI 가 낸 요약 초안 (검증 전): 한국어 제목, 요약, 분야 code
 */
public record PaperSummaryDraft(String translatedTitle, PaperSummary summary, String topicCode) {
}
