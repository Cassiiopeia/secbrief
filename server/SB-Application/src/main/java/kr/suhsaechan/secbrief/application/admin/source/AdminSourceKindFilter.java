package kr.suhsaechan.secbrief.application.admin.source;

import java.util.Arrays;

/**
 * 출처 관리 종류 거르기 3개 (?kind= 값 = 이름): ALL 전체, ARTICLE 기사 출처, PAPER 논문 출처 (#193)
 * 모르는 값·없음 > ALL
 */
public enum AdminSourceKindFilter {
    ALL("전체"),
    ARTICLE("기사"),
    PAPER("논문");

    private final String label;

    AdminSourceKindFilter(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static AdminSourceKindFilter fromParameter(String value) {
        return Arrays.stream(values()).filter(filter -> filter.name().equals(value)).findFirst().orElse(ALL);
    }

    /** 출처 행이 이 거르기에 들어가는지 */
    public boolean includes(AdminSourceRow sourceRow) {
        return switch (this) {
            case ALL -> true;
            case ARTICLE -> !sourceRow.isPaperSource();
            case PAPER -> sourceRow.isPaperSource();
        };
    }
}
