package kr.suhsaechan.secbrief.application.admin.log;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 관리자 로그 조회 (파일): 최신 1쪽·이전 기록, 거르기 5종, .gz 읽기, 인스턴스 구분, 읽을 때 가림, 오류 묶음, 내려받기
 */
class AdminLogQueryServiceTest {

    private static final Instant BASE_TIME = Instant.parse("2026-11-29T00:00:00Z");

    @TempDir
    Path logDirectory;

    private AdminLogQueryService adminLogQueryService;

    @BeforeEach
    void setUpService() {
        adminLogQueryService = new AdminLogQueryService(new LogFileReader(logDirectory.toString(), "blue"),
                Clock.fixed(BASE_TIME.plusSeconds(60), ZoneOffset.UTC));
    }

    @Test
    void returnsNewestPageFirstAndPointsToOlderEntries() throws IOException {
        List<String> lines = new ArrayList<>();
        for (int index = 0; index < AdminLogQueryService.PAGE_SIZE + 20; index++) {
            lines.add(toJsonLine(BASE_TIME.plusSeconds(index), "INFO", "kr.test.Collect", null, "blue", "line " + index));
        }
        writeActiveFile("blue", lines);

        LogSearchResult firstPage = adminLogQueryService.search(condition(null, null, null, "INFO", null));

        assertThat(firstPage.entries()).hasSize(AdminLogQueryService.PAGE_SIZE);
        assertThat(firstPage.entries().getFirst().message()).isEqualTo("line 119");
        assertThat(firstPage.hasOlderEntries()).isTrue();
        LogSearchResult olderPage = adminLogQueryService.search(
                condition(null, null, null, "INFO", null).withTo(firstPage.oldestTimestamp()));
        assertThat(olderPage.entries()).hasSize(20);
        assertThat(olderPage.hasOlderEntries()).isFalse();
    }

    @Test
    void filtersByLevelLoggerRequestIdKeywordAndInstance() throws IOException {
        writeActiveFile("blue", List.of(
                toJsonLine(BASE_TIME, "INFO", "kr.test.Collect", "req-1", "blue", "collected NVD"),
                toJsonLine(BASE_TIME.plusSeconds(1), "WARN", "kr.test.Exception", "req-2", "blue", "rejected 404 path"),
                "not json line",
                toJsonLine(BASE_TIME.plusSeconds(2), "ERROR", "kr.test.Exception", "req-3", "blue", "failed 500 unhandled")));
        writeActiveFile("green", List.of(
                toJsonLine(BASE_TIME.plusSeconds(3), "ERROR", "kr.test.Exception", "req-4", "green", "failed 500 unhandled")));

        assertThat(messages(condition(null, null, null, "WARN", null))).hasSize(3);
        assertThat(messages(condition("collect", null, null, "INFO", null))).containsExactly("collected NVD");
        assertThat(messages(condition(null, "req-2", null, "INFO", null))).containsExactly("rejected 404 path");
        assertThat(messages(condition(null, null, "UNHANDLED", "INFO", null))).hasSize(2);
        assertThat(adminLogQueryService.search(condition(null, null, "unhandled", "INFO", "green")).entries())
                .extracting(LogFileEntry::instance).containsExactly("green");
        assertThat(adminLogQueryService.findInstanceNames()).containsExactly("blue", "green");
        assertThat(adminLogQueryService.countRecentErrorEntries()).isEqualTo(2);
    }

    @Test
    void readsRolledGzipFilesAndMasksOnRead() throws IOException {
        Path instanceDirectory = Files.createDirectories(logDirectory.resolve("blue"));
        try (OutputStream gzipStream = new GZIPOutputStream(Files.newOutputStream(
                instanceDirectory.resolve("secbrief.2026-11-29.0.log.gz")))) {
            gzipStream.write((toJsonLine(BASE_TIME, "WARN", "kr.test.Push", null, "blue",
                    "token ExponentPushToken[secretvalue] sent to carol@example.com") + "\n").getBytes(StandardCharsets.UTF_8));
        }

        List<String> foundMessages = messages(condition(null, null, null, "INFO", null));

        assertThat(foundMessages).containsExactly("token ExponentPushToken[***] sent to c***@example.com");
    }

    @Test
    void groupsRepeatedErrorsIgnoringNumbers() throws IOException {
        writeActiveFile("blue", List.of(
                toJsonLine(BASE_TIME, "WARN", "kr.test.Exception", "req-1", "blue", "rejected 404 : path=/api/v1/articles/1"),
                toJsonLine(BASE_TIME.plusSeconds(1), "WARN", "kr.test.Exception", "req-2", "blue", "rejected 404 : path=/api/v1/articles/2"),
                toJsonLine(BASE_TIME.plusSeconds(2), "ERROR", "kr.test.Collect", "req-3", "blue", "failed 502 : source=NVD")));
        writeActiveFile("green", List.of(
                toJsonLine(BASE_TIME.plusSeconds(3), "WARN", "kr.test.Exception", "req-4", "green", "rejected 404 : path=/api/v1/articles/3")));

        LogErrorSummary errorSummary = adminLogQueryService.summarizeErrors(condition(null, null, null, "WARN", null));

        assertThat(errorSummary.totalEntryCount()).isEqualTo(4);
        LogErrorGroup topGroup = errorSummary.groups().getFirst();
        assertThat(topGroup.count()).isEqualTo(3);
        assertThat(topGroup.messagePattern()).isEqualTo("rejected # : path=/api/v#/articles/#");
        assertThat(topGroup.instances()).containsExactly("blue", "green");
        assertThat(topGroup.lastRequestId()).isEqualTo("req-4");
    }

    @Test
    void writesGzipDownloadWithHeaderAndEntries() throws IOException {
        writeActiveFile("blue", List.of(
                toJsonLine(BASE_TIME, "INFO", "kr.test.Collect", "req-1", "blue", "collected password=abc"),
                toJsonLine(BASE_TIME.plusSeconds(1), "ERROR", "kr.test.Collect", null, "blue", "failed")));
        ByteArrayOutputStream downloadBytes = new ByteArrayOutputStream();

        LogDownloadResult downloadResult = adminLogQueryService.writeDownload(
                condition(null, null, null, "INFO", null), downloadBytes, true);

        String downloadText = new String(new GZIPInputStream(new ByteArrayInputStream(downloadBytes.toByteArray()))
                .readAllBytes(), StandardCharsets.UTF_8);
        assertThat(downloadResult.writtenEntryCount()).isEqualTo(2);
        assertThat(downloadText).startsWith("# secbrief logs : from=")
                .contains(" INFO [blue] [req-1] kr.test.Collect : collected password=***")
                .contains("ERROR [blue] [-] kr.test.Collect : failed");
    }

    @Test
    void clampsRangeLongerThanSevenDays() throws IOException {
        writeActiveFile("blue", List.of(toJsonLine(BASE_TIME, "INFO", "kr.test.Collect", null, "blue", "old")));

        LogSearchResult searchResult = adminLogQueryService.search(new LogSearchCondition(
                BASE_TIME.minusSeconds(30L * 24 * 3600), BASE_TIME.plusSeconds(10L * 24 * 3600), LogSeverity.INFO,
                null, null, null, null));

        assertThat(searchResult.isRangeClamped()).isTrue();
        assertThat(searchResult.entries()).isEmpty();
    }

    private List<String> messages(LogSearchCondition condition) {
        return adminLogQueryService.search(condition).entries().stream().map(LogFileEntry::message).toList();
    }

    private static LogSearchCondition condition(String loggerKeyword, String requestId, String keyword, String level,
                                                String instance) {
        return new LogSearchCondition(BASE_TIME.minusSeconds(3600), BASE_TIME.plusSeconds(3600),
                LogSeverity.valueOf(level), loggerKeyword, requestId, keyword, instance);
    }

    private void writeActiveFile(String instance, List<String> lines) throws IOException {
        Path instanceDirectory = Files.createDirectories(logDirectory.resolve(instance));
        Files.write(instanceDirectory.resolve("secbrief.log"), lines, StandardCharsets.UTF_8);
    }

    private static String toJsonLine(Instant timestamp, String level, String logger, String requestId, String instance,
                                     String message) {
        return "{\"ts\":\"" + timestamp.atOffset(ZoneOffset.ofHours(9)) + "\",\"level\":\"" + level
                + "\",\"logger\":\"" + logger + "\",\"thread\":\"main\""
                + (requestId == null ? "" : ",\"requestId\":\"" + requestId + "\"")
                + ",\"instance\":\"" + instance + "\",\"message\":\"" + message + "\"}";
    }
}
