package kr.suhsaechan.secbrief.common.review;

import java.util.Map;

/**
 * 처리 폼 입력 값 (칸 이름 > 값): 앞뒤 공백 정리, 빈 값은 null
 */
public record ReviewActionInput(Map<String, String> valueByName) {

    public ReviewActionInput {
        valueByName = valueByName == null ? Map.of() : Map.copyOf(valueByName);
    }

    public static ReviewActionInput empty() {
        return new ReviewActionInput(Map.of());
    }

    /** 칸 값 (없거나 비면 null) */
    public String find(String name) {
        String fieldValue = valueByName.get(name);
        return fieldValue == null || fieldValue.isBlank() ? null : fieldValue.strip();
    }
}
