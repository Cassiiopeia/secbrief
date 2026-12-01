package kr.suhsaechan.secbrief.advisory.paper.summary;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummary;
import kr.suhsaechan.secbrief.common.json.JsonSupport;

/**
 * 논문 초록 요약 지시문·사용자 메시지·출력 스키마·응답 해석 (작성·고쳐 쓰기 공통 원본)
 * 출력: {translatedTitle, oneLine, problem, approach, result, topicCode, keywords[]}
 */
public final class PaperSummaryPrompt {

    // 출력 토큰 상한 (한국어 제목 + 문장 4개 + 키워드)
    public static final int MAXIMUM_OUTPUT_TOKENS = 1200;
    // 길이 규칙 (지시문 · PaperSummaryPolicy 검증 공통)
    static final int MAXIMUM_ONE_LINE_LENGTH = 90;
    static final int MAXIMUM_KEY_POINT_LENGTH = 160;
    static final int MAXIMUM_KEYWORD_COUNT = 5;
    static final String UNREADABLE_RESPONSE = "unreadable response";

    private static final String TRANSLATED_TITLE_FIELD = "translatedTitle";
    private static final String ONE_LINE_FIELD = "oneLine";
    private static final String PROBLEM_FIELD = "problem";
    private static final String APPROACH_FIELD = "approach";
    private static final String RESULT_FIELD = "result";
    private static final String TOPIC_CODE_FIELD = "topicCode";
    private static final String KEYWORDS_FIELD = "keywords";
    private static final Map<String, Object> STRING_SCHEMA = Map.of("type", "string");

    private static final String SYSTEM_INSTRUCTION = """
            You write short Korean summaries of security research papers for a Korean security news app.
            Input is JSON with the paper title, venue, source subject hints, the abstract and topic choices.
            Rules:
            - Use ONLY facts stated in the abstract or title. Never add numbers, versions, datasets, products or claims that are not there.
            - Numbers (percentages, counts, speedups, versions) may appear only if the same number appears in the abstract or title.
            - Do not copy abstract sentences. Rewrite in your own words.
            - Write oneLine, problem, approach and result in polite informal Korean (해요체): every sentence ends in "~요."
              (예: "~를 제안했어요.", "~를 확인했어요.", "~할 수 있게 했어요."). Never noun or memo endings such as "~함", "~음", "~됨",
              and never "~습니다" or "~다". Use Hangul, no Hanja.
            - translatedTitle: natural Korean title (a noun phrase, not a sentence), keep product/algorithm names in English, at most 80 characters.
            - oneLine: one sentence, at most %d characters, what the paper contributes.
              (style only, not content: "새 표본 추출 방식으로 기존 기법을 그래프 학습에도 쓸 수 있게 했어요.", not "~적용 가능하게 함")
            - problem: what problem it tackles. approach: how. result: what it found or achieved. Each at most %d characters.
              (style only: problem "기존 방식은 노드끼리 영향을 주고받는 구조를 다루기 어려워요.", not "~다루기 어려움")
            - topicCode: the single best code from the topic choices.
            - keywords: up to %d short Korean or English terms.
            """.formatted(MAXIMUM_ONE_LINE_LENGTH, MAXIMUM_KEY_POINT_LENGTH, MAXIMUM_KEYWORD_COUNT);

    private static final String REPAIR_INSTRUCTION = SYSTEM_INSTRUCTION + """
            The previous draft broke the rules listed in "problems". Rewrite the whole draft so none of the problems remain.
            If a number is not in the abstract, remove it instead of guessing.
            """;

    private PaperSummaryPrompt() {
    }

    public static String toSystemInstruction() {
        return SYSTEM_INSTRUCTION;
    }

    public static String toRepairSystemInstruction() {
        return REPAIR_INSTRUCTION;
    }

    public static String toUserMessage(PaperSummaryRequest request) {
        return PaperPromptJson.toJson(toPaperFields(request));
    }

    /** 고쳐 쓰기 메시지: 논문 입력 + 거절된 초안 + 문제 목록 */
    public static String toRepairUserMessage(PaperSummaryRequest request, PaperSummaryDraft rejectedDraft,
                                             List<String> problems) {
        Map<String, Object> messageFields = toPaperFields(request);
        messageFields.put("previousDraft", toDraftFields(rejectedDraft));
        messageFields.put("problems", problems);
        return PaperPromptJson.toJson(messageFields);
    }

    /**
     * 출력 스키마: 모든 속성 필수, 분야는 선택지 code enum (속성 순서 = 쓰는 순서)
     */
    public static Map<String, Object> toOutputJsonSchema(List<PaperTopicChoice> topicChoices) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(TRANSLATED_TITLE_FIELD, STRING_SCHEMA);
        properties.put(ONE_LINE_FIELD, STRING_SCHEMA);
        properties.put(PROBLEM_FIELD, STRING_SCHEMA);
        properties.put(APPROACH_FIELD, STRING_SCHEMA);
        properties.put(RESULT_FIELD, STRING_SCHEMA);
        properties.put(TOPIC_CODE_FIELD, PaperPromptJson.toTopicCodeSchema(topicChoices));
        properties.put(KEYWORDS_FIELD, Map.of("type", "array", "items", STRING_SCHEMA));
        return PaperPromptJson.toObjectSchema(properties);
    }

    /** 응답 JSON > 초안 (검증 전): JSON 객체가 아니면 실패, 문자열이 아닌 필드는 null */
    public static PaperSummaryOutcome toOutcome(String responseJson) {
        JsonNode responseNode;
        try {
            responseNode = JsonSupport.OBJECT_MAPPER.readTree(responseJson == null ? "" : responseJson);
        } catch (JsonProcessingException exception) {
            return PaperSummaryOutcome.failed(UNREADABLE_RESPONSE);
        }
        if (responseNode == null || !responseNode.isObject()) {
            return PaperSummaryOutcome.failed(UNREADABLE_RESPONSE);
        }
        List<String> keywords = new ArrayList<>();
        for (JsonNode keywordNode : responseNode.path(KEYWORDS_FIELD)) {
            if (keywordNode.isTextual() && !keywordNode.asText().isBlank()) {
                keywords.add(keywordNode.asText().trim());
            }
        }
        PaperSummary summary = new PaperSummary(toText(responseNode, ONE_LINE_FIELD), toText(responseNode, PROBLEM_FIELD),
                toText(responseNode, APPROACH_FIELD), toText(responseNode, RESULT_FIELD), keywords);
        return PaperSummaryOutcome.succeeded(new PaperSummaryDraft(toText(responseNode, TRANSLATED_TITLE_FIELD), summary,
                toText(responseNode, TOPIC_CODE_FIELD)));
    }

    private static Map<String, Object> toPaperFields(PaperSummaryRequest request) {
        Map<String, Object> paperFields = new LinkedHashMap<>();
        paperFields.put("title", request.title());
        paperFields.put("venue", request.venueName());
        paperFields.put("subjectHints", request.subjectHints());
        paperFields.put("abstract", request.abstractText());
        paperFields.put("topicChoices", PaperPromptJson.toTopicChoiceFields(request.topicChoices()));
        return paperFields;
    }

    private static Map<String, Object> toDraftFields(PaperSummaryDraft draft) {
        Map<String, Object> draftFields = new LinkedHashMap<>();
        draftFields.put(TRANSLATED_TITLE_FIELD, draft.translatedTitle());
        draftFields.put(ONE_LINE_FIELD, draft.summary().oneLine());
        draftFields.put(PROBLEM_FIELD, draft.summary().problem());
        draftFields.put(APPROACH_FIELD, draft.summary().approach());
        draftFields.put(RESULT_FIELD, draft.summary().result());
        draftFields.put(TOPIC_CODE_FIELD, draft.topicCode());
        draftFields.put(KEYWORDS_FIELD, draft.summary().keywords());
        return draftFields;
    }

    private static String toText(JsonNode responseNode, String fieldName) {
        JsonNode fieldNode = responseNode.path(fieldName);
        return fieldNode.isTextual() && !fieldNode.asText().isBlank() ? fieldNode.asText().trim() : null;
    }
}
