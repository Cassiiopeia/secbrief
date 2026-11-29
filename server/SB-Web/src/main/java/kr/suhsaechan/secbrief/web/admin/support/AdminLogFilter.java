package kr.suhsaechan.secbrief.web.admin.support;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Optional;
import kr.suhsaechan.secbrief.application.admin.log.LogSearchCondition;
import kr.suhsaechan.secbrief.application.admin.log.LogSeverity;
import kr.suhsaechan.secbrief.common.text.TextTruncation;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 관리자 로그 화면 거르기 값: 요청 파라미터 > 조건, 조건 > 다시 쓸 주소 (쪽 넘김·내려받기·탭이 같은 거르기를 들고 감)
 * 기간 우선순위: before(이전 기록 끝, 밀리초) > from·to(서울 시각) > range(지금부터 거슬러)
 */
public record AdminLogFilter(String range, String fromText, String toText, Long beforeEpochMilliseconds,
                             LogSeverity minimumSeverity, String loggerKeyword, String requestId, String keyword,
                             String instance) {

    // 화면 시각 입력(datetime-local) 형식, 서울 기준
    private static final DateTimeFormatter INPUT_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    // 글 거르기 최대 길이 (그 이상은 자름)
    private static final int MAXIMUM_FILTER_TEXT_LENGTH = 200;
    // to 를 비우면 지금보다 조금 뒤까지 (방금 쓴 줄 포함)
    private static final Duration OPEN_END_MARGIN = Duration.ofMinutes(1);

    /** 빠른 기간 4개: 주소 파라미터 값, 이름, 길이 */
    public enum QuickRange {
        ONE_HOUR("1h", "1시간", Duration.ofHours(1)),
        SIX_HOURS("6h", "6시간", Duration.ofHours(6)),
        ONE_DAY("24h", "24시간", Duration.ofDays(1)),
        SEVEN_DAYS("7d", "7일", Duration.ofDays(7));

        private final String parameterValue;
        private final String label;
        private final Duration duration;

        QuickRange(String parameterValue, String label, Duration duration) {
            this.parameterValue = parameterValue;
            this.label = label;
            this.duration = duration;
        }

        public String getParameterValue() {
            return parameterValue;
        }

        public String getLabel() {
            return label;
        }

        static Optional<QuickRange> fromParameterValue(String parameterValue) {
            return Arrays.stream(values()).filter(quickRange -> quickRange.parameterValue.equals(parameterValue)).findFirst();
        }
    }

    /**
     * 요청 파라미터 > 거르기 값 (모르는 값은 기본값: range defaultRange, 수준 defaultSeverity)
     */
    public static AdminLogFilter of(String range, String fromText, String toText, String before, String level,
                                    String loggerKeyword, String requestId, String keyword, String instance,
                                    QuickRange defaultRange, LogSeverity defaultSeverity) {
        String knownRange = QuickRange.fromParameterValue(range).orElse(defaultRange).getParameterValue();
        return new AdminLogFilter(knownRange, toInputTextOrNull(fromText), toInputTextOrNull(toText),
                parseEpochMillisecondsOrNull(before), LogSeverity.fromName(level).orElse(defaultSeverity),
                truncate(loggerKeyword), truncate(requestId), truncate(keyword), truncate(instance));
    }

    /** 거르기 값 > 조건 (now 기준) */
    public LogSearchCondition toCondition(Instant now) {
        Instant to = beforeEpochMilliseconds != null ? Instant.ofEpochMilli(beforeEpochMilliseconds)
                : (toText != null ? toInstant(toText) : now.plus(OPEN_END_MARGIN));
        Instant from = fromText != null ? toInstant(fromText)
                : to.minus(QuickRange.fromParameterValue(range).orElse(QuickRange.ONE_HOUR).duration);
        return new LogSearchCondition(from, to, minimumSeverity, loggerKeyword, requestId, keyword, instance);
    }

    /** 이 거르기를 들고 가는 주소 (before 는 넣지 않음: 첫 쪽부터) */
    public UriComponentsBuilder toUriBuilder(String path) {
        UriComponentsBuilder uriBuilder = UriComponentsBuilder.fromPath(path)
                .queryParam("range", range)
                .queryParam("level", minimumSeverity.name());
        addIfPresent(uriBuilder, "from", fromText);
        addIfPresent(uriBuilder, "to", toText);
        addIfPresent(uriBuilder, "logger", loggerKeyword);
        addIfPresent(uriBuilder, "requestId", requestId);
        addIfPresent(uriBuilder, "keyword", keyword);
        addIfPresent(uriBuilder, "instance", instance);
        return uriBuilder;
    }

    /** 관리자 기록 내용: 기간·수준·인스턴스·글 거르기 유무 (검색어 자체는 남기지 않음) */
    public String toAuditDetail(LogSearchCondition condition, boolean isGzip) {
        return "from=" + condition.from() + ", to=" + condition.to() + ", level=" + minimumSeverity.name()
                + ", instance=" + (instance == null ? "all" : instance) + ", logger=" + (loggerKeyword != null)
                + ", requestId=" + (requestId != null) + ", keyword=" + (keyword != null)
                + ", format=" + (isGzip ? "gz" : "log");
    }

    private static void addIfPresent(UriComponentsBuilder uriBuilder, String name, String value) {
        if (value != null) {
            uriBuilder.queryParam(name, value);
        }
    }

    // 형식이 맞는 시각 입력만 (아니면 없음)
    private static String toInputTextOrNull(String inputText) {
        if (inputText == null || inputText.isBlank()) {
            return null;
        }
        try {
            LocalDateTime.parse(inputText.trim(), INPUT_FORMATTER);
            return inputText.trim();
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private static Instant toInstant(String inputText) {
        return LocalDateTime.parse(inputText, INPUT_FORMATTER).atZone(SEOUL).toInstant();
    }

    private static Long parseEpochMillisecondsOrNull(String before) {
        if (before == null || before.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(before.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static String truncate(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return TextTruncation.truncateKeepingSurrogatePairs(text.trim(), MAXIMUM_FILTER_TEXT_LENGTH);
    }
}
