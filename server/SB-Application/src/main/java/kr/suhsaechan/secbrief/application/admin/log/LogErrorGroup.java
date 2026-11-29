package kr.suhsaechan.secbrief.application.admin.log;

import java.time.Instant;
import java.util.Set;

/**
 * 경고·오류 묶음 1개 (같은 수준·로거·예외 종류·숫자 뺀 메시지): 건수, 처음·마지막 시각, 인스턴스, 최근 요청 id·메시지
 */
public record LogErrorGroup(LogSeverity severity, String logger, String errorType, String messagePattern, long count,
                            Instant firstSeenAt, Instant lastSeenAt, Set<String> instances, String lastRequestId,
                            String lastMessage) {

    /** 로거 짧은 이름 (마지막 점 뒤) */
    public String shortLogger() {
        return LogFileEntry.toShortLoggerName(logger);
    }
}
