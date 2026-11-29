package kr.suhsaechan.secbrief.application.admin.log;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import kr.suhsaechan.secbrief.common.logging.SensitiveLogMasker;

/**
 * 파일 로그 1줄(JSON, common.logging.JsonLineLogLayout) > 화면·내려받기용 값 (메시지·스택은 읽을 때 한 번 더 가림)
 */
public record LogFileEntry(Instant timestamp, LogSeverity severity, String logger, String thread, String requestId,
                           String instance, String message, String errorType, String exception) {

    // 내려받기 줄의 시각 형식 (파일 ts 와 같음)
    private static final DateTimeFormatter DOWNLOAD_TIMESTAMP_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX").withZone(ZoneId.of("Asia/Seoul"));
    private static final String EMPTY_FIELD_TEXT = "-";

    /**
     * JSON 줄 > 항목 (ts·level 이 없거나 형식이 다르면 없음: 깨진 줄은 건너뜀)
     */
    public static Optional<LogFileEntry> fromJson(JsonNode lineNode) {
        Optional<LogSeverity> severity = LogSeverity.fromName(lineNode.path("level").asText());
        Optional<Instant> timestamp = parseTimestamp(lineNode.path("ts").asText());
        if (severity.isEmpty() || timestamp.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new LogFileEntry(timestamp.get(), severity.get(), textOrNull(lineNode, "logger"),
                textOrNull(lineNode, "thread"), textOrNull(lineNode, "requestId"), textOrNull(lineNode, "instance"),
                SensitiveLogMasker.mask(textOrNull(lineNode, "message")), textOrNull(lineNode, "errorType"),
                SensitiveLogMasker.mask(textOrNull(lineNode, "exception"))));
    }

    /**
     * 내려받기 1건: 시각 수준 [인스턴스] [요청 id] 로거 : 메시지 (+ 다음 줄부터 스택)
     */
    public String toDownloadText() {
        StringBuilder downloadText = new StringBuilder(DOWNLOAD_TIMESTAMP_FORMATTER.format(timestamp))
                .append(' ').append(String.format("%5s", severity.name()))
                .append(" [").append(orEmptyField(instance)).append("] [").append(orEmptyField(requestId)).append("] ")
                .append(orEmptyField(logger)).append(" : ").append(message == null ? "" : message).append('\n');
        if (exception != null) {
            downloadText.append(exception).append('\n');
        }
        return downloadText.toString();
    }

    /** 로거 짧은 이름 (마지막 점 뒤, 화면 표시용) */
    public String shortLogger() {
        return toShortLoggerName(logger);
    }

    /** 로거 전체 이름 > 마지막 점 뒤 (없으면 -) */
    public static String toShortLoggerName(String loggerName) {
        if (loggerName == null) {
            return EMPTY_FIELD_TEXT;
        }
        int lastDotIndex = loggerName.lastIndexOf('.');
        return lastDotIndex < 0 ? loggerName : loggerName.substring(lastDotIndex + 1);
    }

    private static Optional<Instant> parseTimestamp(String timestampText) {
        try {
            return Optional.of(OffsetDateTime.parse(timestampText).toInstant());
        } catch (DateTimeParseException exception) {
            return Optional.empty();
        }
    }

    private static String textOrNull(JsonNode lineNode, String fieldName) {
        JsonNode fieldNode = lineNode.get(fieldName);
        return fieldNode == null || fieldNode.isNull() ? null : fieldNode.asText();
    }

    private static String orEmptyField(String text) {
        return text == null || text.isEmpty() ? EMPTY_FIELD_TEXT : text;
    }
}
