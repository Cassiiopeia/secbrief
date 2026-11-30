package kr.suhsaechan.secbrief.common.config;

import java.math.BigDecimal;
import java.util.List;

/**
 * 설정 값 규칙: 값 종류, 숫자 범위(INT·DECIMAL), 허용 값(ENUM), 최대 길이(STRING·SECRET), 빈 값 허용(선택 STRING)
 * 해당 없는 항목은 null·빈 목록·0·false
 */
public record ConfigValueRule(ConfigValueType valueType, BigDecimal minimumValue, BigDecimal maximumValue,
                              List<String> allowedValues, int maximumLength, boolean isBlankAllowed) {

    public static ConfigValueRule integerBetween(int minimumValue, int maximumValue) {
        return new ConfigValueRule(ConfigValueType.INT, BigDecimal.valueOf(minimumValue),
                BigDecimal.valueOf(maximumValue), List.of(), 0, false);
    }

    public static ConfigValueRule decimalBetween(String minimumValue, String maximumValue) {
        return new ConfigValueRule(ConfigValueType.DECIMAL, new BigDecimal(minimumValue),
                new BigDecimal(maximumValue), List.of(), 0, false);
    }

    public static ConfigValueRule toggle() {
        return new ConfigValueRule(ConfigValueType.BOOLEAN, null, null, List.of(), 0, false);
    }

    public static ConfigValueRule text(int maximumLength) {
        return new ConfigValueRule(ConfigValueType.STRING, null, null, List.of(), maximumLength, false);
    }

    /** 비워 둘 수 있는 글자 값 (비우면 그 기능을 쓰지 않음, 예: KCI 학술지 ID) */
    public static ConfigValueRule optionalText(int maximumLength) {
        return new ConfigValueRule(ConfigValueType.STRING, null, null, List.of(), maximumLength, true);
    }

    public static ConfigValueRule oneOf(String... allowedValues) {
        return new ConfigValueRule(ConfigValueType.ENUM, null, null, List.of(allowedValues), 0, false);
    }

    public static ConfigValueRule secret(int maximumLength) {
        return new ConfigValueRule(ConfigValueType.SECRET, null, null, List.of(), maximumLength, false);
    }
}
