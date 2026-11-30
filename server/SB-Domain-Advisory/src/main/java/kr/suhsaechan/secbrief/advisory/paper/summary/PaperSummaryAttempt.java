package kr.suhsaechan.secbrief.advisory.paper.summary;

import java.util.List;

/**
 * 논문 요약 시도 1회: 작성 > 검증 > 걸리면 고쳐 쓰기 1회 > 다시 검증 (제공자 호출 최대 2회)
 * 제공자 호출 실패(예외)는 그대로 던짐 (호출부가 틱을 멈춤)
 *
 * @param acceptedDraft  통과한 초안 (실패면 null)
 * @param failureReason  실패 사유 (영어 한 줄, 통과면 null)
 * @param modelCallCount 이번 시도의 제공자 호출 수
 * @param hasUnsupportedNumber 마지막 초안에 초록에 없는 수치가 남았는지 (검토 큐 근거)
 */
public record PaperSummaryAttempt(PaperSummaryDraft acceptedDraft, String failureReason, int modelCallCount,
                                  boolean hasUnsupportedNumber) {

    private static final String NUMBER_PROBLEM_PREFIX = "number ";

    public static PaperSummaryAttempt attempt(PaperSummarizer summarizer, PaperSummaryRequest request,
                                              int remainingModelCallCount) {
        PaperSummaryOutcome firstOutcome = summarizer.summarize(request);
        if (!firstOutcome.isSucceeded()) {
            return new PaperSummaryAttempt(null, firstOutcome.failureReason(), 1, false);
        }
        List<String> firstProblems = PaperSummaryPolicy.findProblems(firstOutcome.draft(), request);
        if (firstProblems.isEmpty()) {
            return new PaperSummaryAttempt(firstOutcome.draft(), null, 1, false);
        }
        // 하루 호출 상한에 닿았으면 고쳐 쓰지 않고 실패
        if (remainingModelCallCount < 2) {
            return failedBy(firstProblems, 1);
        }
        PaperSummaryOutcome repairedOutcome = summarizer.repair(request, firstOutcome.draft(), firstProblems);
        if (!repairedOutcome.isSucceeded()) {
            return new PaperSummaryAttempt(null, repairedOutcome.failureReason(), 2, false);
        }
        List<String> repairedProblems = PaperSummaryPolicy.findProblems(repairedOutcome.draft(), request);
        return repairedProblems.isEmpty()
                ? new PaperSummaryAttempt(repairedOutcome.draft(), null, 2, false)
                : failedBy(repairedProblems, 2);
    }

    public boolean isAccepted() {
        return acceptedDraft != null;
    }

    private static PaperSummaryAttempt failedBy(List<String> problems, int modelCallCount) {
        boolean hasUnsupportedNumber = problems.stream().anyMatch(problem -> problem.startsWith(NUMBER_PROBLEM_PREFIX));
        return new PaperSummaryAttempt(null, problems.get(0), modelCallCount, hasUnsupportedNumber);
    }
}
