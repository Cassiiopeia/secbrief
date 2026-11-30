package kr.suhsaechan.secbrief.common.review;

import java.util.List;

/**
 * 처리 폼 칸 1개: 이름(폼 값 키), 이름표, 종류(글·고르기), 필수, 최대 길이, 빈칸 안내, 고르기 선택지 + 빈 선택지 이름, 이름표 보임
 * 기본값은 대상마다 다라 ReviewKindHandler.toDefaultValues
 */
public record ReviewActionField(String name, String label, ReviewActionFieldType type, boolean isRequired, int maximumLength,
                                String placeholder, List<ReviewFieldOption> options, String emptyOptionLabel,
                                boolean isLabelVisible) {

    public static ReviewActionField text(String name, String label, boolean isRequired, int maximumLength, String placeholder) {
        return new ReviewActionField(name, label, ReviewActionFieldType.TEXT, isRequired, maximumLength, placeholder,
                List.of(), null, true);
    }

    /** 고르기 칸 (빈 선택지 이름이 null 이면 빈 선택지 없음) */
    public static ReviewActionField select(String name, String label, boolean isRequired, List<ReviewFieldOption> options,
                                           String emptyOptionLabel) {
        return new ReviewActionField(name, label, ReviewActionFieldType.SELECT, isRequired, 0, null, List.copyOf(options),
                emptyOptionLabel, true);
    }

    /** 이름표를 숨긴 칸 (읽기 프로그램용 이름은 "대상 이름 + 이름표") */
    public ReviewActionField withHiddenLabel() {
        return new ReviewActionField(name, label, type, isRequired, maximumLength, placeholder, options, emptyOptionLabel, false);
    }

    public boolean isSelect() {
        return type == ReviewActionFieldType.SELECT;
    }
}
