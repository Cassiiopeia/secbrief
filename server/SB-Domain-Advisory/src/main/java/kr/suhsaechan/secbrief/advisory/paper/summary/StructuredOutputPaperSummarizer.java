package kr.suhsaechan.secbrief.advisory.paper.summary;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletion;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletionClient;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletionRequest;
import kr.suhsaechan.secbrief.advisory.ai.calllog.AiCallType;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 논문 요약 흐름 (제공자 공통): 지시문·스키마 > 설정으로 고른 제공자 호출(제공자 우선순위·키·호출 기록 재사용) > 응답 해석
 * 한 호출에 논문 1편, 예외는 제공자 호출 실패뿐
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StructuredOutputPaperSummarizer implements PaperSummarizer {

    private final StructuredCompletionClient structuredCompletionClient;

    @Override
    public String getProviderCode() {
        return structuredCompletionClient.getProviderCode();
    }

    @Override
    public boolean isAvailable() {
        return structuredCompletionClient.isAvailable();
    }

    @Override
    public PaperSummaryOutcome summarize(PaperSummaryRequest request) {
        return requestSummary(AiCallType.PAPER_SUMMARY, PaperSummaryPrompt.toSystemInstruction(),
                PaperSummaryPrompt.toUserMessage(request), request);
    }

    @Override
    public PaperSummaryOutcome repair(PaperSummaryRequest request, PaperSummaryDraft rejectedDraft, List<String> problems) {
        return requestSummary(AiCallType.PAPER_SUMMARY_REPAIR, PaperSummaryPrompt.toRepairSystemInstruction(),
                PaperSummaryPrompt.toRepairUserMessage(request, rejectedDraft, problems), request);
    }

    private PaperSummaryOutcome requestSummary(AiCallType callType, String systemInstruction, String userMessage,
                                               PaperSummaryRequest request) {
        if (!isAvailable()) {
            throw new CustomException(ErrorCode.AI_API_ERROR, "provider not configured");
        }
        StructuredCompletion completion = structuredCompletionClient.requestCompletion(new StructuredCompletionRequest(
                callType, systemInstruction, userMessage, PaperSummaryPrompt.toOutputJsonSchema(request.topicChoices()),
                PaperSummaryPrompt.MAXIMUM_OUTPUT_TOKENS));
        if (completion.isRefused()) {
            return PaperSummaryOutcome.failed("refused");
        }
        if (completion.isTruncated()) {
            log.warn("[paper summary] truncated : provider={}", getProviderCode());
            return PaperSummaryOutcome.failed("truncated");
        }
        return PaperSummaryPrompt.toOutcome(completion.responseJson());
    }
}
