package kr.suhsaechan.secbrief.advisory.summary;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.ai.calllog.AiCallType;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletion;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletionClient;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletionRequest;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 요약 흐름 (제공자 공통): 프롬프트·스키마 만들기 > 제공자 호출(StructuredCompletionClient) > 응답 해석
 * 작성과 고쳐 쓰기는 지시문·사용자 메시지만 다름. 한 호출에 기사 1건 (출력이 길어 묶으면 잘림·기사 간 사실 섞임 위험), 예외는 호출 실패뿐
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StructuredOutputArticleSummarizer implements ArticleSummarizer {

    // 설정으로 고른 제공자 (제목 분석과 같은 구현)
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
    public ArticleSummaryOutcome summarize(ArticleSummaryRequest request) {
        return requestSummary(AiCallType.SUMMARY, ArticleSummaryPrompt.toSystemInstruction(request.writingKind()),
                ArticleSummaryPrompt.toUserMessage(request));
    }

    @Override
    public ArticleSummaryOutcome repair(ArticleSummaryRequest request, ArticleBrief rejectedDraft,
                                        List<SummaryProblem> problems) {
        return requestSummary(AiCallType.SUMMARY_REPAIR, ArticleSummaryPrompt.toRepairSystemInstruction(request.writingKind()),
                ArticleSummaryPrompt.toRepairUserMessage(request, rejectedDraft, problems));
    }

    @Override
    public ArticleSummaryOutcome shortenOneLine(ArticleSummaryRequest request, ArticleBrief draft) {
        StructuredCompletion completion = requestCompletion(AiCallType.SUMMARY_REPAIR,
                ArticleSummaryPrompt.toShortenSystemInstruction(), ArticleSummaryPrompt.toShortenUserMessage(request, draft),
                ArticleSummaryPrompt.toShortenOutputJsonSchema());
        return toFailureOutcome(completion)
                .orElseGet(() -> ArticleSummaryPrompt.toShortenedOutcome(completion.responseJson(), draft));
    }

    // callType: 작성 SUMMARY, 고쳐 쓰기 SUMMARY_REPAIR (호출 기록에서 고쳐 쓰기 비율을 셈)
    private ArticleSummaryOutcome requestSummary(AiCallType callType, String systemInstruction, String userMessage) {
        StructuredCompletion completion = requestCompletion(callType, systemInstruction, userMessage,
                ArticleSummaryPrompt.toOutputJsonSchema());
        return toFailureOutcome(completion).orElseGet(() -> ArticleSummaryPrompt.toOutcome(completion.responseJson()));
    }

    private StructuredCompletion requestCompletion(AiCallType callType, String systemInstruction, String userMessage,
                                                   Map<String, Object> outputJsonSchema) {
        if (!isAvailable()) {
            throw new CustomException(ErrorCode.AI_API_ERROR, "provider not configured");
        }
        return structuredCompletionClient.requestCompletion(new StructuredCompletionRequest(
                callType,
                systemInstruction,
                userMessage,
                outputJsonSchema,
                ArticleSummaryPrompt.MAXIMUM_OUTPUT_TOKENS));
    }

    // 거부·잘림 > 실패 결과 (정상이면 빈 값)
    private Optional<ArticleSummaryOutcome> toFailureOutcome(StructuredCompletion completion) {
        if (completion.isRefused()) {
            return Optional.of(ArticleSummaryOutcome.failed("refused"));
        }
        // 잘린 응답: 끊긴 브리핑을 싣지 않음 (JSON 도 닫히지 않음)
        if (completion.isTruncated()) {
            log.warn("[article summary] truncated : provider={}", getProviderCode());
            return Optional.of(ArticleSummaryOutcome.failed("truncated"));
        }
        return Optional.empty();
    }
}
