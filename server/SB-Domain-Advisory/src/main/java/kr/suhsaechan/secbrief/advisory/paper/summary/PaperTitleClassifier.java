package kr.suhsaechan.secbrief.advisory.paper.summary;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.ai.ArticleTitleAnalysisPolicy;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletion;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletionClient;
import kr.suhsaechan.secbrief.advisory.ai.StructuredCompletionRequest;
import kr.suhsaechan.secbrief.advisory.ai.calllog.AiCallType;
import kr.suhsaechan.secbrief.common.json.JsonSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 초록 없는 논문 제목 분류 (학회 페이지·Crossref 제목만 있는 논문): 제목 여러 개 > 한국어 제목 + 분야 (호출 1번)
 * 요약은 쓰지 않음, 원문에 없는 수치·한자가 든 번역은 버림 (분야만 씀)
 */
@Component
@RequiredArgsConstructor
public class PaperTitleClassifier {

    // 호출 1번에 싣는 제목 수
    public static final int TITLES_PER_REQUEST = 20;
    private static final int MAXIMUM_OUTPUT_TOKENS = 3000;
    private static final int MAXIMUM_TRANSLATED_TITLE_LENGTH = 80;
    private static final String ITEMS_FIELD = "items";
    private static final String INDEX_FIELD = "index";
    private static final String TRANSLATED_TITLE_FIELD = "translatedTitle";
    private static final String TOPIC_CODE_FIELD = "topicCode";
    private static final String SYSTEM_INSTRUCTION = """
            You translate security research paper titles into natural Korean and pick one research topic for each.
            Input is JSON with indexed titles and topic choices. Only the title is known; do not guess beyond it.
            - translatedTitle: Korean, keep product/algorithm/attack names in English, Hangul only, at most %d characters.
            - topicCode: the single best code from the topic choices.
            Return one item per input index.
            """.formatted(MAXIMUM_TRANSLATED_TITLE_LENGTH);

    private final StructuredCompletionClient structuredCompletionClient;

    public boolean isAvailable() {
        return structuredCompletionClient.isAvailable();
    }

    /**
     * 제목들 분류: 반환은 입력 순번 > 결과 (응답에 없는 순번은 빠짐), 제공자 호출 실패는 예외 그대로
     */
    public Map<Integer, PaperTitleClassification> classify(List<String> titles, List<PaperTopicChoice> topicChoices) {
        StructuredCompletion completion = structuredCompletionClient.requestCompletion(new StructuredCompletionRequest(
                AiCallType.PAPER_TITLE_CLASSIFICATION, SYSTEM_INSTRUCTION, toUserMessage(titles, topicChoices),
                toOutputJsonSchema(topicChoices), MAXIMUM_OUTPUT_TOKENS));
        if (completion.isRefused() || completion.isTruncated()) {
            return Map.of();
        }
        return readClassifications(completion.responseJson(), titles, topicChoices);
    }

    /** 제목 분류 1건: 한국어 제목(검증에 걸리면 null), 분야 code */
    public record PaperTitleClassification(String translatedTitle, String topicCode) {
    }

    private static Map<Integer, PaperTitleClassification> readClassifications(String responseJson, List<String> titles,
                                                                              List<PaperTopicChoice> topicChoices) {
        JsonNode itemsNode;
        try {
            itemsNode = JsonSupport.OBJECT_MAPPER.readTree(responseJson == null ? "" : responseJson).path(ITEMS_FIELD);
        } catch (JsonProcessingException exception) {
            return Map.of();
        }
        List<String> topicCodes = topicChoices.stream().map(PaperTopicChoice::code).toList();
        Map<Integer, PaperTitleClassification> classificationByIndex = new HashMap<>();
        for (JsonNode itemNode : itemsNode) {
            int index = itemNode.path(INDEX_FIELD).asInt(-1);
            String topicCode = itemNode.path(TOPIC_CODE_FIELD).asText(null);
            if (index < 0 || index >= titles.size() || !topicCodes.contains(topicCode)) {
                continue;
            }
            String translatedTitle = itemNode.path(TRANSLATED_TITLE_FIELD).asText(null);
            classificationByIndex.put(index, new PaperTitleClassification(
                    isAcceptableTitle(translatedTitle, titles.get(index)) ? translatedTitle.trim() : null, topicCode));
        }
        return classificationByIndex;
    }

    // 번역 제목 검증: 빈 값·길이 초과·원문에 없는 수치·한자면 버림
    private static boolean isAcceptableTitle(String translatedTitle, String originalTitle) {
        return translatedTitle != null && !translatedTitle.isBlank()
                && translatedTitle.length() <= MAXIMUM_TRANSLATED_TITLE_LENGTH
                && PaperSummaryPolicy.findNumbersNotInSource(translatedTitle, originalTitle).isEmpty()
                && ArticleTitleAnalysisPolicy.findHanjaNotInOriginal(originalTitle, translatedTitle).isEmpty();
    }

    private static String toUserMessage(List<String> titles, List<PaperTopicChoice> topicChoices) {
        Map<String, Object> messageFields = new LinkedHashMap<>();
        List<Map<String, Object>> indexedTitles = new ArrayList<>();
        for (int index = 0; index < titles.size(); index++) {
            indexedTitles.add(Map.of(INDEX_FIELD, index, "title", titles.get(index)));
        }
        messageFields.put("titles", indexedTitles);
        messageFields.put("topicChoices", PaperPromptJson.toTopicChoiceFields(topicChoices));
        return PaperPromptJson.toJson(messageFields);
    }

    private static Map<String, Object> toOutputJsonSchema(List<PaperTopicChoice> topicChoices) {
        Map<String, Object> itemProperties = new LinkedHashMap<>();
        itemProperties.put(INDEX_FIELD, Map.of("type", "integer"));
        itemProperties.put(TRANSLATED_TITLE_FIELD, Map.of("type", "string"));
        itemProperties.put(TOPIC_CODE_FIELD, PaperPromptJson.toTopicCodeSchema(topicChoices));
        return PaperPromptJson.toObjectSchema(Map.of(ITEMS_FIELD,
                Map.of("type", "array", "items", PaperPromptJson.toObjectSchema(itemProperties))));
    }
}
