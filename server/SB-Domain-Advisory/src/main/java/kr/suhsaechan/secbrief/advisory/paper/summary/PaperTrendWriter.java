package kr.suhsaechan.secbrief.advisory.paper.summary;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletion;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletionClient;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletionRequest;
import kr.suhsaechan.secbrief.advisory.ai.calllog.AiCallType;
import kr.suhsaechan.secbrief.advisory.policy.PoliteSentencePolicy;
import kr.suhsaechan.secbrief.common.json.JsonSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 주간 연구 트렌드 단락 쓰기 (분야 1개 = 호출 1~2회): 그 주 논문 요약 > 한국어 해요체 한 단락 > 검증 > 걸리면 고쳐 쓰기 1회
 * 검증 4개(길이, 입력에 없는 수치, 해요체 아닌 문장, 지난주 0편인데 비교 문장) 끝내 걸리면 empty: 관리자가 직접 쓰거나 비워 둠
 */
@Component
@RequiredArgsConstructor
public class PaperTrendWriter {

    // 단락 최대 길이 (지시문 · 검증 공통)
    static final int MAXIMUM_TREND_LENGTH = 400;
    private static final int MAXIMUM_OUTPUT_TOKENS = 800;
    private static final String TREND_FIELD = "trend";
    // 지난주와 비교하는 말 ("지난주", "전주", "+31", "비교할 데이터"): 지난주 0편이면 쓰지 않음
    private static final Pattern PREVIOUS_WEEK_COMPARISON = Pattern.compile("지난\\s?주|전주|(?<![\\p{L}+])[+＋]\\d|비교(할| 가능한|할 수 있는) ?데이터");
    private static final String SYSTEM_INSTRUCTION = """
            You write one short Korean paragraph about this week's research trend in one security topic for a Korean security app.
            Input is JSON with the topic, paper counts and AI summaries of this week's papers (not the papers themselves).
            Rules:
            - Use only what the summaries say. Group them into 1-3 research directions and name them plainly.
            - Numbers may appear only if they are the given counts or appear in the summaries. Do not compute differences or percentages.
            - previousWeekCount is given only when last week had papers. If it is missing, never mention last week at all:
              no comparison, no "+N", no "지난주"/"전주", and no sentence saying there is nothing to compare.
            - Polite informal Korean (해요체): every sentence ends in "~요." (예: "~연구가 많았어요.", "~방향으로 나뉘었어요.",
              "~를 다룬 논문이 눈에 띄었어요."). Never memo endings such as "~음", "~함", "~됨", "~이뤘음",
              and never "~습니다" or "~다". Hangul only, at most %d characters.
            - Do not list every paper. Do not invent product names or claims.
            """.formatted(MAXIMUM_TREND_LENGTH);
    private static final String REPAIR_INSTRUCTION = SYSTEM_INSTRUCTION + """
            The previous paragraph in "previousDraft" broke the rules listed in "problems". Rewrite the whole paragraph so none remain.
            """;

    private final StructuredCompletionClient structuredCompletionClient;

    public boolean isAvailable() {
        return structuredCompletionClient.isAvailable();
    }

    /** 단락 1개: 작성 > 검증 > 걸리면 고쳐 쓰기 1회 > 다시 검증 (제공자 호출 실패는 예외 그대로) */
    public Optional<String> write(PaperTrendInput input) {
        Optional<String> firstTrend = requestTrend(AiCallType.PAPER_TREND, SYSTEM_INSTRUCTION, toUserMessage(input));
        if (firstTrend.isEmpty()) {
            return Optional.empty();
        }
        List<String> firstProblems = findProblems(firstTrend.get(), input);
        if (firstProblems.isEmpty()) {
            return firstTrend;
        }
        Map<String, Object> repairMessageFields = toMessageFields(input);
        repairMessageFields.put("previousDraft", firstTrend.get());
        repairMessageFields.put("problems", firstProblems);
        return requestTrend(AiCallType.PAPER_TREND_REPAIR, REPAIR_INSTRUCTION, PaperPromptJson.toJson(repairMessageFields))
                .filter(repairedTrend -> findProblems(repairedTrend, input).isEmpty());
    }

    /** 검증 통과 여부 (findProblems 가 비었는지) */
    static boolean isAcceptable(String trend, PaperTrendInput input) {
        return findProblems(trend, input).isEmpty();
    }

    /** 문제 목록 (영어 한 줄씩, 고쳐 쓰기 지시에 그대로 실림): 길이, 입력에 없는 수치 + 문체 */
    static List<String> findProblems(String trend, PaperTrendInput input) {
        List<String> problems = new ArrayList<>();
        if (trend.length() > MAXIMUM_TREND_LENGTH) {
            problems.add("trend must be at most " + MAXIMUM_TREND_LENGTH + " characters");
        }
        StringBuilder sourceText = new StringBuilder()
                .append(input.paperCount()).append(' ').append(input.previousWeekCount());
        input.papers().forEach(paper -> sourceText.append(' ').append(paper.title()).append(' ')
                .append(paper.oneLine()).append(' ').append(paper.result()));
        for (String numberToken : PaperSummaryPolicy.findNumbersNotInSource(trend, sourceText.toString())) {
            problems.add("number " + numberToken + " is not in the counts or summaries");
        }
        problems.addAll(findStyleProblems(trend, input.previousWeekCount()));
        return problems;
    }

    /**
     * 저장된 단락이 지금 문체 규칙에 걸리는지 (해요체 아님, 지난주 0편인데 비교): 주기 작업이 자동 초안을 다시 쓸지 판단
     */
    public static boolean hasStyleProblem(String trend, int previousWeekCount) {
        return !findStyleProblems(trend, previousWeekCount).isEmpty();
    }

    // 문체 문제 2개: 해요체 아닌 문장, 지난주 0편인데 비교하는 말
    private static List<String> findStyleProblems(String trend, int previousWeekCount) {
        List<String> problems = new ArrayList<>();
        PoliteSentencePolicy.findNonPoliteSentence(trend).ifPresent(sentence ->
                problems.add(PaperSummaryPolicy.NOT_POLITE_PROBLEM_FORMAT.formatted(TREND_FIELD, sentence)));
        if (previousWeekCount == 0 && PREVIOUS_WEEK_COMPARISON.matcher(trend).find()) {
            problems.add("last week had no papers, remove every comparison with last week");
        }
        return problems;
    }

    // 응답 1개 > 단락 (거절·잘림·읽을 수 없는 응답은 empty)
    private Optional<String> requestTrend(AiCallType callType, String systemInstruction, String userMessage) {
        StructuredCompletion completion = structuredCompletionClient.requestCompletion(new StructuredCompletionRequest(
                callType, systemInstruction, userMessage, toOutputJsonSchema(), MAXIMUM_OUTPUT_TOKENS));
        if (completion.isRefused() || completion.isTruncated()) {
            return Optional.empty();
        }
        return readTrend(completion.responseJson());
    }

    private static String toUserMessage(PaperTrendInput input) {
        return PaperPromptJson.toJson(toMessageFields(input));
    }

    // previousWeekCount 는 지난주 논문이 있을 때만 실음 (0편 주에 비교 문장을 쓰지 않게)
    private static Map<String, Object> toMessageFields(PaperTrendInput input) {
        Map<String, Object> messageFields = new LinkedHashMap<>();
        messageFields.put("topic", input.topicName());
        messageFields.put("paperCount", input.paperCount());
        if (input.previousWeekCount() > 0) {
            messageFields.put("previousWeekCount", input.previousWeekCount());
        }
        messageFields.put("papers", input.papers());
        return messageFields;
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
