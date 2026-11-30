package kr.suhsaechan.secbrief.advisory.paper.summary;

/**
 * 제공자 호출 1회 결과: 초안 또는 실패 사유 (영어 고정 문구: refused, truncated, unreadable response)
 */
public record PaperSummaryOutcome(PaperSummaryDraft draft, String failureReason) {

    public static PaperSummaryOutcome succeeded(PaperSummaryDraft draft) {
        return new PaperSummaryOutcome(draft, null);
    }

    public static PaperSummaryOutcome failed(String failureReason) {
        return new PaperSummaryOutcome(null, failureReason);
    }

    public boolean isSucceeded() {
        return draft != null;
    }
}
