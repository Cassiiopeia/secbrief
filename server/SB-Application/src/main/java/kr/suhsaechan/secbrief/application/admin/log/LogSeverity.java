package kr.suhsaechan.secbrief.application.admin.log;

import java.util.Arrays;
import java.util.Optional;

/**
 * 로그 수준 5개 (낮은 것부터): 파일 JSON level 값 = 이름. 최소 수준 거르기에 순서를 씀
 */
public enum LogSeverity {
    TRACE, DEBUG, INFO, WARN, ERROR;

    public boolean isAtLeast(LogSeverity minimumSeverity) {
        return compareTo(minimumSeverity) >= 0;
    }

    /** 이름 > 수준 (모르는 값은 없음) */
    public static Optional<LogSeverity> fromName(String name) {
        return Arrays.stream(values()).filter(severity -> severity.name().equals(name)).findFirst();
    }
}
