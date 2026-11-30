package kr.suhsaechan.secbrief.advisory.paper.summary;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletion;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletionClient;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletionRequest;
import kr.suhsaechan.secbrief.advisory.ai.calllog.AiCallType;
import kr.suhsaechan.secbrief.common.json.JsonSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 주간 연구 트렌드 단락 쓰기 (분야 1개 = 호출 1회): 그 주 논문 요약 > 한국어 한 단락
 * 검증에 걸리면(빈 값, 길이, 입력에 없는 수치) empty: 관리자가 직접 쓰거나 비워 둠
 */
@Component
@RequiredArgsConstructor
public class PaperTrendWriter {

    // 단락 최대 길이 (지시문 · 검증 공통)
    static final int MAXIMUM_TREND_LENGTH = 400;
    private static final int MAXIMUM_OUTPUT_TOKENS = 800;
    private static final String TREND_FIELD = "trend";
    private static final String SYSTEM_INSTRUCTION = """
            You write one short Korean paragraph about this week's research trend in one security topic for a Korean security app.
            Input is JSON with the topic, paper counts and AI summaries of this week's papers (not the papers themselves).
            Rules:
            - Use only what the summaries say. Group them into 1-3 research directions and name them plainly.
            - Numbers may appear only if they are the given counts or appear in the summaries.
            - Plain noun-ending Korean sentences (예: "~연구가 많았음"), Hangul only, at most %d characters.
            - Do not list every paper. Do not invent product names or claims.
            """.formatted(MAXIMUM_TREND_LENGTH);

    private final StructuredCompletionClient structuredCompletionClient;

    public boolean isAvailable() {
        return structuredCompletionClient.isAvailable();
    }

    /** 단락 1개 (제공자 호출 실패는 예외 그대로) */
    public Optional<String> write(PaperTrendInput input) {
        StructuredCompletion completion = structuredCompletionClient.requestCompletion(new StructuredCompletionRequest(
                AiCallType.PAPER_TREND, SYSTEM_INSTRUCTION, toUserMessage(input), toOutputJsonSchema(), MAXIMUM_OUTPUT_TOKENS));
        if (completion.isRefused() || completion.isTruncated()) {
            return Optional.empty();
        }
        return readTrend(completion.responseJson()).filter(trend -> isAcceptable(trend, input));
    }

    /** 검증: 길이 안 + 수치는 입력(건수·요약)에 있는 값만 */
    static boolean isAcceptable(String trend, PaperTrendInput input) {
        if (trend.length() > MAXIMUM_TREND_LENGTH) {
            return false;
        }
        StringBuilder sourceText = new StringBuilder()
                .append(input.paperCount()).append(' ').append(input.previousWeekCount());
        input.papers().forEach(paper -> sourceText.append(' ').append(paper.title()).append(' ')
                .append(paper.oneLine()).append(' ').append(paper.result()));
        return PaperSummaryPolicy.findNumbersNotInSource(trend, sourceText.toString()).isEmpty();
    }

    private static String toUserMessage(PaperTrendInput input) {
        Map<String, Object> messageFields = new LinkedHashMap<>();
        messageFields.put("topic", input.topicName());
        messageFields.put("paperCount", input.paperCount());
        messageFields.put("previousWeekCount", input.previousWeekCount());
        messageFields.put("papers", input.papers());
        return PaperPromptJson.toJson(messageFields);
    }

    private static Map<String, Object> toOutputJsonSchema() {
        return PaperPromptJson.toObjectSchema(Map.of(TREND_FIELD, Map.of("type", "string")));
    }

    private static Optional<String> readTrend(String responseJson) {
        try {
            JsonNode trendNode = JsonSupport.OBJECT_MAPPER.readTree(responseJson == null ? "" : responseJson).path(TREND_FIELD);
            return trendNode.isTextual() && !trendNode.asText().isBlank()
                    ? Optional.of(trendNode.asText().trim())
                    : Optional.empty();
        } catch (JsonProcessingException exception) {
            return Optional.empty();
        }
    }
}
