package kr.suhsaechan.secbrief.application.admin.log;

import java.time.Instant;
import java.util.Locale;

/**
 * 로그 거르기 조건: 기간(from 이상 to 미만), 최소 수준, 로거 포함 글, 요청 id 일치, 검색어(메시지·스택), 인스턴스
 * 글 조건은 비어 있으면 거르지 않음. 검색어·로거는 대소문자 무시
 */
public record LogSearchCondition(Instant from, Instant to, LogSeverity minimumSeverity, String loggerKeyword,
                                 String requestId, String keyword, String instance) {

    public LogSearchCondition {
        loggerKeyword = toLowerCaseOrNull(loggerKeyword);
        requestId = blankToNull(requestId);
        keyword = toLowerCaseOrNull(keyword);
        instance = blankToNull(instance);
    }

    public boolean isWithinRange(Instant timestamp) {
        return !timestamp.isBefore(from) && timestamp.isBefore(to);
    }

    /** 원본 줄 빠른 거르기: 검색어가 줄 어디에도 없으면 JSON 을 읽지 않음 */
    public boolean isPossiblyMatchingRawLine(String rawLine) {
        return keyword == null || rawLine.toLowerCase(Locale.ROOT).contains(keyword);
    }

    public boolean isMatching(LogFileEntry entry) {
        return isWithinRange(entry.timestamp())
                && entry.severity().isAtLeast(minimumSeverity)
                && (loggerKeyword == null || containsIgnoringCase(entry.logger(), loggerKeyword))
                && (requestId == null || requestId.equals(entry.requestId()))
                && (keyword == null || containsIgnoringCase(entry.message(), keyword)
                        || containsIgnoringCase(entry.exception(), keyword));
    }

    /** 같은 조건에 기간 끝만 바꿈 (이전 기록 더 보기) */
    public LogSearchCondition withTo(Instant newTo) {
        return new LogSearchCondition(from, newTo, minimumSeverity, loggerKeyword, requestId, keyword, instance);
    }

    private static boolean containsIgnoringCase(String text, String lowerCaseKeyword) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(lowerCaseKeyword);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    private static String toLowerCaseOrNull(String text) {
        String trimmedText = blankToNull(text);
        return trimmedText == null ? null : trimmedText.toLowerCase(Locale.ROOT);
    }
}
