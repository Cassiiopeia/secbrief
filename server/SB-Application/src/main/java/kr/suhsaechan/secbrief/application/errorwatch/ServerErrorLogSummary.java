package kr.suhsaechan.secbrief.application.errorwatch;

import java.util.regex.Pattern;

/**
 * ERROR 로그 요약 형식: 만들기, 오류 종류 묶음 이름 뽑기
 * 형식: "예외 @클래스:줄 | 메시지 틀", 우리 코드 위치가 없으면 "예외 | 메시지 틀", 예외가 없으면 메시지 틀만
 */
public final class ServerErrorLogSummary {

    private static final String TEMPLATE_DELIMITER = " | ";
    private static final String LOCATION_PREFIX = " @";
    // 예외 부분: "이름 @클래스:줄" 또는 "…Exception|Error|Throwable" (메시지 틀 안의 | 와 구분)
    private static final Pattern THROWABLE_PART = Pattern.compile("[\\w$]+ @[\\w$]+:-?\\d+|[\\w$]*(Exception|Error|Throwable)");

    private ServerErrorLogSummary() {
    }

    /** location: "클래스:줄" (우리 코드 위치가 없으면 null) */
    public static String ofThrowable(String exceptionName, String location, String messageTemplate) {
        return exceptionName + (location == null ? "" : LOCATION_PREFIX + location) + TEMPLATE_DELIMITER + messageTemplate;
    }

    /** 오류 종류 이름: 예외 + 발생 위치 > 예외 (로거) > 로거: 메시지 틀 */
    public static String toGroupName(String loggerName, String summary) {
        int delimiterIndex = summary.indexOf(TEMPLATE_DELIMITER);
        String throwablePart = delimiterIndex < 0 ? "" : summary.substring(0, delimiterIndex);
        if (!THROWABLE_PART.matcher(throwablePart).matches()) {
            return loggerName + ": " + summary;
        }
        return throwablePart.contains(LOCATION_PREFIX) ? throwablePart : throwablePart + " (" + loggerName + ")";
    }
}
