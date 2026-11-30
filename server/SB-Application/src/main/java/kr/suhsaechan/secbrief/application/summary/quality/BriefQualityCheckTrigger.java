package kr.suhsaechan.secbrief.application.summary.quality;

/**
 * 점검 시점 2개 (brief_quality_check.check_trigger, 검토 대상 나온 곳): 이름표는 관리자 화면용
 */
public enum BriefQualityCheckTrigger {
    // 새 브리핑 저장 직후 (요약 틱·다시 요약 작업, 저장할 때 쓴 원문 글로)
    SAVE("새 브리핑"),
    // 관리자 일괄 점검 (원문 글을 다시 받아서)
    BATCH("일괄 점검");

    private final String label;

    BriefQualityCheckTrigger(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** 나온 곳 값 > 이름표 (모르는 값이면 null) */
    public static String toLabel(String triggerName) {
        for (BriefQualityCheckTrigger trigger : values()) {
            if (trigger.name().equals(triggerName)) {
                return trigger.label;
            }
        }
        return null;
    }
}
