package kr.suhsaechan.secbrief.application.admin.paper;

import java.util.Arrays;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus;

/**
 * 논문 목록 조건: 요약 상태, 출처 code, 분야 code, 숨김(hidden 숨김만 · visible 보이는 것만 · 그 외 전체), 제목 검색, 쪽(1부터)
 * 모르는 값은 조건 없음으로 맞춤 (거부하지 않음)
 */
public record AdminPaperSearch(
        PaperSummaryStatus summaryStatus,
        String sourceCode,
        String topicCode,
        String visibility,
        String titleQuery,
        int pageNumber
) {

    public static final String VISIBILITY_HIDDEN = "hidden";
    public static final String VISIBILITY_VISIBLE = "visible";
    // 제목 검색어 최대 길이
    private static final int MAXIMUM_TITLE_QUERY_LENGTH = 100;

    /** 화면 입력 > 조건 (빈 값·모르는 값 > null) */
    public static AdminPaperSearch of(String summaryStatus, String sourceCode, String topicCode, String visibility,
                                      String titleQuery, int pageNumber) {
        return new AdminPaperSearch(toSummaryStatus(summaryStatus), toBlankAsNull(sourceCode), toBlankAsNull(topicCode),
                VISIBILITY_HIDDEN.equals(visibility) || VISIBILITY_VISIBLE.equals(visibility) ? visibility : null,
                toTitleQuery(titleQuery), Math.max(1, pageNumber));
    }

    public boolean isHiddenOnly() {
        return VISIBILITY_HIDDEN.equals(visibility);
    }

    public boolean isVisibleOnly() {
        return VISIBILITY_VISIBLE.equals(visibility);
    }

    private static PaperSummaryStatus toSummaryStatus(String value) {
        return Arrays.stream(PaperSummaryStatus.values()).filter(status -> status.name().equals(value)).findFirst()
                .orElse(null);
    }

    private static String toTitleQuery(String value) {
        String trimmed = toBlankAsNull(value);
        if (trimmed == null) {
            return null;
        }
        return trimmed.length() > MAXIMUM_TITLE_QUERY_LENGTH ? trimmed.substring(0, MAXIMUM_TITLE_QUERY_LENGTH) : trimmed;
    }

    private static String toBlankAsNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
