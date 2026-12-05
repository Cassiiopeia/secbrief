package kr.suhsaechan.secbrief.advisory.summary;

import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/**
 * 요약 시도 1회 (운영 서버·로컬 적재 도구 공통): 작성 > 검증 > 걸린 곳이 있으면 고쳐 쓰기 1회 > 검증 > 더 나은 쪽
 * > 거부 이유가 한 줄 결론 길이뿐이면 한 줄 결론만 줄이기 1회 > 검증
 * 제공자 호출은 시도마다 최대 3회, 기사마다 최대 9회 (시도 3회: ArticleSummaryState.MAXIMUM_ATTEMPT_COUNT)
 */
@Slf4j
public final class ArticleSummaryHarness {

    // 시도 1회의 제공자 호출 상한: 작성 1 + 고쳐 쓰기 1 + 한 줄 결론 줄이기 1
    public static final int MAXIMUM_MODEL_CALLS_PER_ATTEMPT = 3;
    // 고쳐 쓰기까지 하려면 남아 있어야 하는 호출 수
    private static final int MODEL_CALLS_WITH_REPAIR = 2;

    private static final String REPAIR_FAILURE_SEPARATOR = " > repair: ";
    private static final String SHORTEN_FAILURE_SEPARATOR = " > shorten: ";

    private ArticleSummaryHarness() {
    }

    /**
     * remainingModelCallCount: 지금 쓸 수 있는 제공자 호출 수 (1 이면 고쳐 쓰기를 하지 않음, 호출부가 1 이상일 때만 부름)
     * 작성 호출의 예외는 그대로 던짐 (제공자 장애), 고쳐 쓰기 호출의 예외는 첫 초안이 통과했으면 그 초안으로 끝냄
     */
    public static ArticleSummaryAttempt attempt(ArticleSummarizer summarizer, ArticleSummaryRequest request,
                                                int remainingModelCallCount) {
        // 작성
        ArticleSummaryOutcome firstOutcome = summarizer.summarize(request);
        if (!firstOutcome.isSuccessful()) {
            return new ArticleSummaryAttempt(null, firstOutcome.failureReason(), 1, null, null, false, List.of());
        }
        ArticleBrief firstDraft = firstOutcome.brief();
        ArticleSummaryValidation firstValidation =
                validate(request, firstDraft);
        if (firstValidation.isClean() || remainingModelCallCount < MODEL_CALLS_WITH_REPAIR) {
            return toAttempt(firstValidation, firstValidation.rejectionReason(), 1, firstDraft, firstValidation, false,
                    toFirstRejectionLogLines(firstDraft, firstValidation));
        }

        // 고쳐 쓰기 (걸린 곳: 필수 필드 거부 또는 버린 선택 필드·목록 항목)
        ArticleSummaryOutcome repairOutcome;
        try {
            repairOutcome = summarizer.repair(request, firstDraft, firstValidation.problems());
        } catch (RuntimeException exception) {
            if (!firstValidation.isAccepted()) {
                throw exception;
            }
            log.warn("[article summary] repair call failed, kept first draft : cause={}", exception.getClass().getSimpleName());
            return toAttempt(firstValidation, null, 1, firstDraft, firstValidation, false, List.of());
        }
        if (!repairOutcome.isSuccessful()) {
            ArticleSummaryAttempt repairFailedAttempt = toAttempt(firstValidation,
                    firstValidation.rejectionReason() + REPAIR_FAILURE_SEPARATOR + repairOutcome.failureReason(),
                    MODEL_CALLS_WITH_REPAIR, firstDraft, firstValidation, false,
                    toFirstRejectionLogLines(firstDraft, firstValidation));
            return shortenOneLineIfOnlyTooLong(summarizer, request, repairFailedAttempt, firstDraft, firstValidation,
                    remainingModelCallCount);
        }
        ArticleSummaryValidation repairValidation =
                validate(request, repairOutcome.brief());
        if (isRepairBetter(firstValidation, repairValidation)) {
            return toAttempt(repairValidation, null, MODEL_CALLS_WITH_REPAIR, firstDraft, firstValidation, true,
                    List.of());
        }
        // 거부 로그: 첫 초안 + 고쳐 쓴 초안 (통과한 쪽은 빈 목록)
        List<String> rejectionLogLines = new ArrayList<>(toFirstRejectionLogLines(firstDraft, firstValidation));
        rejectionLogLines.addAll(ArticleSummaryRejectionLogText.toRejectionLogLines(
                ArticleSummaryRejectionLogText.REPAIR_STAGE, repairOutcome.brief(), repairValidation));
        ArticleSummaryAttempt rejectedAttempt = toAttempt(firstValidation,
                firstValidation.rejectionReason() + REPAIR_FAILURE_SEPARATOR + repairValidation.rejectionReason(),
                MODEL_CALLS_WITH_REPAIR, firstDraft, firstValidation, false, rejectionLogLines);
        // 줄일 초안: 고쳐 쓴 글이 먼저, 아니면 첫 초안
        boolean isRepairDraftShortenable = repairValidation.isRejectedOnlyByLongOneLine();
        return shortenOneLineIfOnlyTooLong(summarizer, request, rejectedAttempt,
                isRepairDraftShortenable ? repairOutcome.brief() : firstDraft,
                isRepairDraftShortenable ? repairValidation : firstValidation, remainingModelCallCount);
    }

    private static ArticleSummaryValidation validate(ArticleSummaryRequest request, ArticleBrief brief) {
        return ArticleSummaryPolicy.validate(request.title(), request.sourceText(), request.sourceFacts(), brief);
    }

    // 거부 시도 + 줄일 초안 > 한 줄 결론 길이만 걸렸고 호출이 남았으면 줄이기 > 통과하면 그 글, 아니면 거부 유지
    // 첫 초안이 통과였던 시도(거부 아님)는 그대로, 줄이기 호출의 예외는 던짐 (제공자 장애: 다음 틱에 다시)
    private static ArticleSummaryAttempt shortenOneLineIfOnlyTooLong(ArticleSummarizer summarizer,
                                                                     ArticleSummaryRequest request,
                                                                     ArticleSummaryAttempt rejectedAttempt,
                                                                     ArticleBrief draft,
                                                                     ArticleSummaryValidation draftValidation,
                                                                     int remainingModelCallCount) {
        if (rejectedAttempt.isAccepted() || !draftValidation.isRejectedOnlyByLongOneLine()
                || remainingModelCallCount < MAXIMUM_MODEL_CALLS_PER_ATTEMPT) {
            return rejectedAttempt;
        }
        ArticleSummaryOutcome shortenOutcome = summarizer.shortenOneLine(request, draft);
        if (!shortenOutcome.isSuccessful()) {
            return toRejectedShortenAttempt(rejectedAttempt, shortenOutcome.failureReason(), List.of());
        }
        ArticleSummaryValidation shortenValidation =
                validate(request, shortenOutcome.brief());
        if (!shortenValidation.isAccepted()) {
            return toRejectedShortenAttempt(rejectedAttempt, shortenValidation.rejectionReason(),
                    ArticleSummaryRejectionLogText.toRejectionLogLines(
                            ArticleSummaryRejectionLogText.SHORTEN_STAGE, shortenOutcome.brief(), shortenValidation));
        }
        return new ArticleSummaryAttempt(shortenValidation.acceptedBrief(), null, MAXIMUM_MODEL_CALLS_PER_ATTEMPT,
                rejectedAttempt.firstDraft(), rejectedAttempt.firstDraftValidation(), true, List.of());
    }

    // 줄이기도 실패: 사유·거부 로그를 이어 붙임
    private static ArticleSummaryAttempt toRejectedShortenAttempt(ArticleSummaryAttempt rejectedAttempt,
                                                                  String shortenFailureReason,
                                                                  List<String> shortenRejectionLogLines) {
        List<String> rejectionLogLines = new ArrayList<>(rejectedAttempt.rejectionLogLines());
        rejectionLogLines.addAll(shortenRejectionLogLines);
        return new ArticleSummaryAttempt(null,
                rejectedAttempt.failureReason() + SHORTEN_FAILURE_SEPARATOR + shortenFailureReason,
                MAXIMUM_MODEL_CALLS_PER_ATTEMPT, rejectedAttempt.firstDraft(), rejectedAttempt.firstDraftValidation(),
                false, rejectionLogLines);
    }

    private static List<String> toFirstRejectionLogLines(ArticleBrief firstDraft, ArticleSummaryValidation firstValidation) {
        return ArticleSummaryRejectionLogText.toRejectionLogLines(
                ArticleSummaryRejectionLogText.FIRST_STAGE, firstDraft, firstValidation);
    }

    // 고쳐 쓴 글을 쓰는 조건: 통과했고, 첫 초안이 거부였거나 걸린 곳이 늘지 않음 (통과한 첫 초안을 더 나쁜 글로 바꾸지 않음)
    private static boolean isRepairBetter(ArticleSummaryValidation firstValidation, ArticleSummaryValidation repairValidation) {
        if (!repairValidation.isAccepted()) {
            return false;
        }
        return !firstValidation.isAccepted() || repairValidation.problems().size() <= firstValidation.problems().size();
    }

    // 고른 검증 결과 > 시도 결과 (통과면 실패 사유 없음)
    private static ArticleSummaryAttempt toAttempt(ArticleSummaryValidation chosenValidation, String failureReason,
                                                   int modelCallCount, ArticleBrief firstDraft,
                                                   ArticleSummaryValidation firstValidation, boolean isRepairedBriefUsed,
                                                   List<String> rejectionLogLines) {
        return new ArticleSummaryAttempt(chosenValidation.acceptedBrief(),
                chosenValidation.isAccepted() ? null : failureReason,
                modelCallCount, firstDraft, firstValidation, isRepairedBriefUsed,
                chosenValidation.isAccepted() ? List.of() : rejectionLogLines);
    }
}
