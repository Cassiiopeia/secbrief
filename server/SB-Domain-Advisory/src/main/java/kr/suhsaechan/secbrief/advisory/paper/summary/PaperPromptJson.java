package kr.suhsaechan.secbrief.advisory.paper.summary;

import com.fasterxml.jackson.core.JsonProcessingException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.json.JsonSupport;

/**
 * 논문 AI 호출 3종(요약·제목 분류·트렌드) 공통: 사용자 메시지 JSON, 객체 출력 스키마, 분야 선택지 표기
 */
final class PaperPromptJson {

    private PaperPromptJson() {
    }

    /** 사용자 메시지 필드 > JSON 문자열 */
    static String toJson(Map<String, Object> messageFields) {
        try {
            return JsonSupport.OBJECT_MAPPER.writeValueAsString(messageFields);
        } catch (JsonProcessingException exception) {
            throw new CustomException(ErrorCode.AI_API_ERROR, "request is not serializable");
        }
    }

    /** 객체 스키마: 적은 속성 모두 필수, 그 밖의 속성 금지 (속성 순서 = 쓰는 순서) */
    static Map<String, Object> toObjectSchema(Map<String, Object> properties) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.copyOf(properties.keySet()));
        schema.put("additionalProperties", false);
        return schema;
    }

    /** 분야 code enum 스키마 */
    static Map<String, Object> toTopicCodeSchema(List<PaperTopicChoice> topicChoices) {
        return Map.of("type", "string", "enum", topicChoices.stream().map(PaperTopicChoice::code).toList());
    }

    /** 분야 선택지 > 메시지 표기 [{code, meaning}] */
    static List<Map<String, String>> toTopicChoiceFields(List<PaperTopicChoice> topicChoices) {
        return topicChoices.stream()
                .map(choice -> Map.of("code", choice.code(), "meaning", choice.aiDescription()))
                .toList();
    }
}
