package kr.suhsaechan.secbrief.advisory.summary;

import java.util.List;

/**
 * 브리핑 검증 결과: 받아들인 브리핑(acceptedBrief) 또는 거부 사유(rejectionReason, 로그용 영어 사유) + 걸린 곳 목록
 * problems: 거부면 필수 필드(한 줄 결론, 무슨 일)가 걸린 곳 포함, 통과면 버린 선택 필드·목록 항목만 (비어 있으면 흠 없는 통과)
 */
public record ArticleSummaryValidation(ArticleBrief acceptedBrief, String rejectionReason, List<SummaryProblem> problems) {

    public ArticleSummaryValidation {
        problems = problems == null ? List.of() : List.copyOf(problems);
    }

    public static ArticleSummaryValidation accepted(ArticleBrief acceptedBrief, List<SummaryProblem> problems) {
        return new ArticleSummaryValidation(acceptedBrief, null, problems);
    }

    public static ArticleSummaryValidation rejected(String rejectionReason, List<SummaryProblem> problems) {
        return new ArticleSummaryValidation(null, rejectionReason, problems);
    }

    public boolean isAccepted() {
        return acceptedBrief != null;
    }

    /** 거부 이유가 한 줄 결론 길이뿐인지 (필수 필드 중 한 줄 결론만, 길이 초과로 걸림) */
    public boolean isRejectedOnlyByLongOneLine() {
        if (isAccepted()) {
            return false;
        }
        boolean isWhatHappenedRejected = problems.stream()
                .anyMatch(problem -> ArticleSummaryPrompt.WHAT_HAPPENED_FIELD.equals(problem.fieldName()));
        boolean isOneLineTooLong = problems.stream()
                .anyMatch(problem -> ArticleSummaryPrompt.ONE_LINE_FIELD.equals(problem.fieldName())
                        && ArticleSummaryPolicy.REASON_TOO_LONG.equals(problem.reason()));
        return !isWhatHappenedRejected && isOneLineTooLong;
    }

    /** 걸린 곳 없이 통과했는지 (고쳐 쓸 필요 없음) */
    public boolean isClean() {
        return isAccepted() && problems.isEmpty();
    }
}
