package kr.suhsaechan.secbrief.application.feedback.admin;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.common.json.JsonSupport;

/**
 * 진단 JSON (schemaVersion 1) > 관리자 화면 값: 요약 표, 타임라인, API 호출, 로그, JS 오류, 요청 id 목록
 * 너그럽게 읽음: 없는 칸·형식이 다른 칸은 빈 값 (앱 버전마다 칸이 달라도 화면은 열림)
 */
public record FeedbackDiagnosticsView(boolean isReadable, int schemaVersion, String collectedAtText,
                                      List<SummarySection> summarySections, List<TimelineEntry> timelineEntries,
                                      List<ApiCallRow> apiCallRows, List<LogRow> logRows, List<JsErrorRow> jsErrorRows,
                                      List<String> requestIds) {

    // 시각 표기: 서울 MM-dd HH:mm:ss (같은 날 안에서 순서가 보이게 초까지)
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss").withZone(SeoulCalendar.SEOUL);
    private static final String EMPTY_TEXT = "-";
    // 요약 표 묶음 6개: JSON 묶음 이름 > 화면 제목, 칸 이름 > 화면 이름 (순서대로)
    private static final List<SectionDefinition> SUMMARY_SECTION_DEFINITIONS = List.of(
            new SectionDefinition("app", "앱", List.of(
                    Map.entry("version", "버전"), Map.entry("buildNumber", "빌드 번호"),
                    Map.entry("updateId", "OTA 업데이트 id"), Map.entry("isDevelopmentBuild", "개발 빌드"))),
            new SectionDefinition("device", "기기", List.of(
                    Map.entry("platform", "플랫폼"), Map.entry("osVersion", "OS 버전"), Map.entry("model", "모델"),
                    Map.entry("manufacturer", "제조사"), Map.entry("isPhysicalDevice", "실기기"),
                    Map.entry("screenWidthPoints", "화면 너비(pt)"), Map.entry("screenHeightPoints", "화면 높이(pt)"),
                    Map.entry("pixelRatio", "화면 배율"))),
            new SectionDefinition("locale", "언어·시간대", List.of(
                    Map.entry("languageTag", "언어"), Map.entry("timeZone", "시간대"))),
            new SectionDefinition("accessibility", "화면 설정", List.of(
                    Map.entry("fontScale", "글자 크기 배율"), Map.entry("colorScheme", "밝게·어둡게"),
                    Map.entry("isReduceMotionEnabled", "동작 줄이기"), Map.entry("isScreenReaderEnabled", "화면 읽기"))),
            new SectionDefinition("network", "네트워크", List.of(
                    Map.entry("type", "연결 종류"), Map.entry("isConnected", "연결됨"),
                    Map.entry("isInternetReachable", "인터넷 닿음"))),
            new SectionDefinition("notifications", "알림 설정 요약", List.of(
                    Map.entry("permissionStatus", "알림 권한"), Map.entry("enabledAlertCategoryCount", "켠 알림 종류 수"),
                    Map.entry("interestCount", "관심 기술 수"), Map.entry("isQuietHoursEnabled", "방해 금지"),
                    Map.entry("deliveryMode", "받는 방식"))));

    /**
     * 진단 JSON > 화면 값 (null 이면 빈 값, 못 읽으면 isReadable=false)
     */
    public static FeedbackDiagnosticsView parse(String diagnosticsJson) {
        if (diagnosticsJson == null) {
            return empty(true);
        }
        JsonNode root;
        try {
            root = JsonSupport.OBJECT_MAPPER.readTree(diagnosticsJson);
        } catch (JsonProcessingException exception) {
            return empty(false);
        }
        if (root == null || !root.isObject()) {
            return empty(false);
        }
        List<ApiCallRow> apiCallRows = toApiCallRows(root.path("apiCalls"));
        List<LogRow> logRows = toLogRows(root.path("logs"));
        List<JsErrorRow> jsErrorRows = toJsErrorRows(root.path("jsErrors"));
        List<TimelineEntry> breadcrumbEntries = toBreadcrumbEntries(root.path("breadcrumbs"));
        return new FeedbackDiagnosticsView(true, root.path("schemaVersion").asInt(0),
                toTimeText(textOrNull(root.path("collectedAt"))), toSummarySections(root),
                toTimeline(breadcrumbEntries, apiCallRows, logRows, jsErrorRows),
                apiCallRows, logRows, jsErrorRows, toRequestIds(apiCallRows));
    }

    public boolean hasContent() {
        return !summarySections.isEmpty() || !timelineEntries.isEmpty() || !logRows.isEmpty();
    }

    private static FeedbackDiagnosticsView empty(boolean isReadable) {
        return new FeedbackDiagnosticsView(isReadable, 0, EMPTY_TEXT, List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of());
    }

    // 요약 표: 정한 칸만 순서대로 (값이 없는 칸은 뺌, 묶음 전체가 비면 묶음도 뺌)
    private static List<SummarySection> toSummarySections(JsonNode root) {
        List<SummarySection> sections = new ArrayList<>();
        for (SectionDefinition definition : SUMMARY_SECTION_DEFINITIONS) {
            JsonNode sectionNode = root.path(definition.jsonName());
            List<LabelValue> rows = new ArrayList<>();
            for (Map.Entry<String, String> field : definition.fields()) {
                String valueText = toValueText(sectionNode.path(field.getKey()));
                if (valueText != null) {
                    rows.add(new LabelValue(field.getValue(), valueText));
                }
            }
            if (!rows.isEmpty()) {
                sections.add(new SummarySection(definition.title(), rows));
            }
        }
        return sections;
    }

    private static List<TimelineEntry> toBreadcrumbEntries(JsonNode breadcrumbsNode) {
        List<TimelineEntry> entries = new ArrayList<>();
        for (JsonNode breadcrumb : iterable(breadcrumbsNode)) {
            String at = textOrNull(breadcrumb.path("at"));
            entries.add(new TimelineEntry(at, toTimeText(at), "SCREEN", "화면", textOr(breadcrumb.path("path"), EMPTY_TEXT),
                    "ghost"));
        }
        return entries;
    }

    private static List<ApiCallRow> toApiCallRows(JsonNode apiCallsNode) {
        List<ApiCallRow> rows = new ArrayList<>();
        for (JsonNode apiCall : iterable(apiCallsNode)) {
            String at = textOrNull(apiCall.path("at"));
            int status = apiCall.path("status").asInt(0);
            String errorCode = textOrNull(apiCall.path("errorCode"));
            rows.add(new ApiCallRow(at, toTimeText(at), textOr(apiCall.path("method"), "GET"),
                    textOr(apiCall.path("path"), EMPTY_TEXT), status,
                    apiCall.path("durationMilliseconds").isNumber() ? apiCall.path("durationMilliseconds").asLong() : null,
                    errorCode, textOrNull(apiCall.path("requestId")), status == 0 || status >= 400 || errorCode != null));
        }
        return rows;
    }

    private static List<LogRow> toLogRows(JsonNode logsNode) {
        List<LogRow> rows = new ArrayList<>();
        for (JsonNode logNode : iterable(logsNode)) {
            String at = textOrNull(logNode.path("at"));
            rows.add(new LogRow(at, toTimeText(at), textOr(logNode.path("level"), "info"), textOr(logNode.path("message"), "")));
        }
        return rows;
    }

    private static List<JsErrorRow> toJsErrorRows(JsonNode jsErrorsNode) {
        List<JsErrorRow> rows = new ArrayList<>();
        for (JsonNode jsError : iterable(jsErrorsNode)) {
            String at = textOrNull(jsError.path("at"));
            rows.add(new JsErrorRow(at, toTimeText(at), textOr(jsError.path("name"), "Error"),
                    textOr(jsError.path("message"), ""), textOr(jsError.path("stack"), ""), jsError.path("isFatal").asBoolean(false)));
        }
        return rows;
    }

    // 타임라인: 화면 이동 + API 호출 + 경고·오류 로그 + JS 오류를 시각순 (시각 없는 항목은 맨 앞)
    private static List<TimelineEntry> toTimeline(List<TimelineEntry> breadcrumbEntries, List<ApiCallRow> apiCallRows,
                                                  List<LogRow> logRows, List<JsErrorRow> jsErrorRows) {
        List<TimelineEntry> entries = new ArrayList<>(breadcrumbEntries);
        for (ApiCallRow apiCallRow : apiCallRows) {
            String statusText = apiCallRow.status() == 0 ? "응답 없음" : String.valueOf(apiCallRow.status());
            String detail = apiCallRow.method() + " " + apiCallRow.path() + " · " + statusText
                    + (apiCallRow.errorCode() == null ? "" : " · " + apiCallRow.errorCode());
            entries.add(new TimelineEntry(apiCallRow.at(), apiCallRow.timeText(), "API", "API", detail,
                    apiCallRow.isFailure() ? "error" : "info"));
        }
        for (LogRow logRow : logRows) {
            if (!"info".equals(logRow.level())) {
                entries.add(new TimelineEntry(logRow.at(), logRow.timeText(), "LOG", "로그 " + logRow.level(),
                        logRow.message(), "error".equals(logRow.level()) ? "error" : "warning"));
            }
        }
        for (JsErrorRow jsErrorRow : jsErrorRows) {
            entries.add(new TimelineEntry(jsErrorRow.at(), jsErrorRow.timeText(), "JS_ERROR", "JS 오류",
                    jsErrorRow.name() + ": " + jsErrorRow.message(), "error"));
        }
        entries.sort(Comparator.comparing(TimelineEntry::at, Comparator.nullsFirst(Comparator.naturalOrder())));
        return entries;
    }

    // 요청 id: API 호출 순서대로, 겹치면 한 번
    private static List<String> toRequestIds(List<ApiCallRow> apiCallRows) {
        LinkedHashSet<String> requestIds = new LinkedHashSet<>();
        apiCallRows.stream().map(ApiCallRow::requestId).filter(requestId -> requestId != null).forEach(requestIds::add);
        return List.copyOf(requestIds);
    }

    // 값 > 글자: 참·거짓은 예·아니요, 비었으면 null
    private static String toValueText(JsonNode valueNode) {
        if (valueNode.isMissingNode() || valueNode.isNull()) {
            return null;
        }
        if (valueNode.isBoolean()) {
            return valueNode.asBoolean() ? "예" : "아니요";
        }
        String valueText = valueNode.isValueNode() ? valueNode.asText() : valueNode.toString();
        return valueText.isBlank() ? null : valueText;
    }

    // ISO 시각 > 서울 표기 (못 읽으면 원문, 없으면 -)
    private static String toTimeText(String isoInstant) {
        if (isoInstant == null) {
            return EMPTY_TEXT;
        }
        try {
            return TIME_FORMATTER.format(Instant.parse(isoInstant));
        } catch (DateTimeParseException exception) {
            return isoInstant;
        }
    }

    private static Iterable<JsonNode> iterable(JsonNode arrayNode) {
        return arrayNode.isArray() ? arrayNode : List.of();
    }

    private static String textOrNull(JsonNode valueNode) {
        return valueNode.isValueNode() && !valueNode.isNull() && !valueNode.asText().isBlank() ? valueNode.asText() : null;
    }

    private static String textOr(JsonNode valueNode, String fallbackText) {
        String text = textOrNull(valueNode);
        return text == null ? fallbackText : text;
    }

    private record SectionDefinition(String jsonName, String title, List<Map.Entry<String, String>> fields) {
    }

    /** 요약 표 묶음 1개: 제목, 칸들 */
    public record SummarySection(String title, List<LabelValue> rows) {
    }

    public record LabelValue(String label, String value) {
    }

    /** 타임라인 1줄: 원래 시각(정렬용), 표기 시각, 종류(SCREEN·API·LOG·JS_ERROR), 이름, 내용, 배지 색 */
    public record TimelineEntry(String at, String timeText, String kind, String kindLabel, String detail, String tone) {
    }

    /** API 호출 1건: 시각, 메서드, 경로(쿼리 가림), 상태(0 = 응답 없음), 소요 ms, 에러 코드, 요청 id, 실패 여부 */
    public record ApiCallRow(String at, String timeText, String method, String path, int status, Long durationMilliseconds,
                             String errorCode, String requestId, boolean isFailure) {
    }

    public record LogRow(String at, String timeText, String level, String message) {
    }

    public record JsErrorRow(String at, String timeText, String name, String message, String stack, boolean isFatal) {
    }
}
