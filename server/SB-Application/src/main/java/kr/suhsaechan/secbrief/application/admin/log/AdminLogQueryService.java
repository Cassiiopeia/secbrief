package kr.suhsaechan.secbrief.application.admin.log;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.zip.GZIPOutputStream;
import kr.suhsaechan.secbrief.common.text.TextTruncation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 관리자 로그 조회: 거른 최신 항목 1쪽, 경고·오류 묶음, 내려받기 (모두 파일을 한 줄씩 훑고 담는 건수에 상한)
 * 기간은 최대 7일로 줄임. 메시지·스택은 LogFileEntry 가 읽을 때 민감값을 가린 값
 */
@Service
@RequiredArgsConstructor
public class AdminLogQueryService {

    // 한 번에 훑는 최대 기간 (넘으면 끝 기준으로 줄임)
    public static final Duration MAXIMUM_SEARCH_RANGE = Duration.ofDays(7);
    // 화면 1쪽 항목 수
    public static final int PAGE_SIZE = 100;
    // 요청 1번에 읽는 최대 줄 수 (운영 하루 약 500줄, 상한은 폭주 대비)
    public static final long MAXIMUM_SCANNED_LINE_COUNT = 2_000_000;
    // 내려받기 최대 항목 수 (넘으면 끝에 잘렸다는 줄)
    public static final int MAXIMUM_DOWNLOAD_ENTRY_COUNT = 200_000;
    // 오류 묶음 최대 개수 (넘는 새 묶음은 건수만 셈), 화면에 보이는 묶음 수
    public static final int MAXIMUM_ERROR_GROUP_COUNT = 300;
    public static final int SHOWN_ERROR_GROUP_COUNT = 50;
    // 묶음 메시지 틀 최대 길이
    private static final int MAXIMUM_MESSAGE_PATTERN_LENGTH = 160;
    // 묶음 키에서 숫자(id·건수·시간)는 # 로
    private static final Pattern DIGITS = Pattern.compile("\\d+");
    private static final String DIGITS_REPLACEMENT = "#";
    // 내려받기 머리·꼬리 줄 (# 로 시작)
    private static final String DOWNLOAD_HEADER_FORMAT = "# secbrief logs : from=%s, to=%s, minimumLevel=%s, instance=%s%n";
    private static final String DOWNLOAD_TRUNCATED_LINE = "# truncated : download limit " + MAXIMUM_DOWNLOAD_ENTRY_COUNT + " entries%n";
    private static final String DOWNLOAD_SCAN_LIMIT_LINE = "# truncated : scan limit " + MAXIMUM_SCANNED_LINE_COUNT + " lines%n";

    // 대시보드 신호: 최근 24시간 ERROR 수, 60초 동안 같은 값 (대시보드를 열 때마다 파일을 훑지 않게)
    public static final Duration RECENT_ERROR_WINDOW = Duration.ofDays(1);
    private static final Duration RECENT_ERROR_COUNT_CACHE_DURATION = Duration.ofSeconds(60);

    private static final Comparator<LogFileEntry> OLDEST_FIRST = Comparator.comparing(LogFileEntry::timestamp);

    private final LogFileReader logFileReader;
    private final Clock clock;
    private volatile CachedErrorCount cachedRecentErrorCount;

    /** 지금 서버 인스턴스 이름 */
    public String currentInstance() {
        return logFileReader.currentInstance();
    }

    /** 고를 수 있는 인스턴스 이름 (폴더 기준) */
    public List<String> findInstanceNames() {
        return logFileReader.findInstanceNames();
    }

    /** 인스턴스 값 확인 (형식이 다르면 전체로) */
    public String toKnownInstanceOrNull(String instanceName) {
        return logFileReader.isInstanceName(instanceName) ? instanceName : null;
    }

    /**
     * 최근 24시간 ERROR 항목 수 (60초 캐시, 줄 수 상한까지만 셈)
     */
    public long countRecentErrorEntries() {
        Instant now = clock.instant();
        CachedErrorCount cachedErrorCount = cachedRecentErrorCount;
        if (cachedErrorCount != null && now.isBefore(cachedErrorCount.countedAt().plus(RECENT_ERROR_COUNT_CACHE_DURATION))) {
            return cachedErrorCount.errorCount();
        }
        long[] errorCount = {0};
        logFileReader.scan(new LogSearchCondition(now.minus(RECENT_ERROR_WINDOW), now, LogSeverity.ERROR, null, null, null,
                null), MAXIMUM_SCANNED_LINE_COUNT, entry -> {
            errorCount[0]++;
            return true;
        });
        cachedRecentErrorCount = new CachedErrorCount(now, errorCount[0]);
        return errorCount[0];
    }

    /**
     * 최신순 1쪽: 기간 줄이기 > 훑으며 최신 PAGE_SIZE 건만 쥠(가장 오래된 것부터 버림) > 최신순 정렬
     */
    public LogSearchResult search(LogSearchCondition requestedCondition) {
        LogSearchCondition condition = toClampedCondition(requestedCondition);
        PriorityQueue<LogFileEntry> newestEntries = new PriorityQueue<>(PAGE_SIZE + 1, OLDEST_FIRST);
        long[] matchedCount = {0};
        LogScanResult scanResult = logFileReader.scan(condition, MAXIMUM_SCANNED_LINE_COUNT, entry -> {
            matchedCount[0]++;
            newestEntries.offer(entry);
            if (newestEntries.size() > PAGE_SIZE) {
                newestEntries.poll();
            }
            return true;
        });
        List<LogFileEntry> entries = new ArrayList<>(newestEntries);
        entries.sort(OLDEST_FIRST.reversed());
        Instant oldestTimestamp = entries.isEmpty() ? null : entries.getLast().timestamp();
        return new LogSearchResult(entries, matchedCount[0] > PAGE_SIZE, oldestTimestamp, scanResult.scannedLineCount(),
                scanResult.isScanLimitReached(), condition != requestedCondition);
    }

    /**
     * 경고·오류 묶음: 같은 수준·로거·예외 종류·숫자 뺀 메시지끼리 > 건수 많은 순 SHOWN_ERROR_GROUP_COUNT 개
     */
    public LogErrorSummary summarizeErrors(LogSearchCondition requestedCondition) {
        LogSearchCondition condition = toClampedCondition(requestedCondition);
        Map<ErrorGroupKey, ErrorGroupAccumulator> accumulatorByKey = new HashMap<>();
        long[] entryCounts = {0, 0};
        LogScanResult scanResult = logFileReader.scan(condition, MAXIMUM_SCANNED_LINE_COUNT, entry -> {
            entryCounts[0]++;
            ErrorGroupKey key = ErrorGroupKey.of(entry);
            ErrorGroupAccumulator accumulator = accumulatorByKey.get(key);
            if (accumulator == null && accumulatorByKey.size() >= MAXIMUM_ERROR_GROUP_COUNT) {
                entryCounts[1]++;
                return true;
            }
            accumulatorByKey.computeIfAbsent(key, ignored -> new ErrorGroupAccumulator()).add(entry);
            return true;
        });
        List<LogErrorGroup> groups = accumulatorByKey.entrySet().stream()
                .map(keyAndAccumulator -> keyAndAccumulator.getValue().toGroup(keyAndAccumulator.getKey()))
                .sorted(Comparator.comparingLong(LogErrorGroup::count).reversed()
                        .thenComparing(LogErrorGroup::lastSeenAt, Comparator.reverseOrder()))
                .limit(SHOWN_ERROR_GROUP_COUNT)
                .toList();
        return new LogErrorSummary(groups, entryCounts[0], entryCounts[1], scanResult.scannedLineCount(),
                scanResult.isScanLimitReached(), condition != requestedCondition);
    }

    /**
     * 내려받기: 머리 줄 > 항목을 파일 순서대로 바로 씀(.gz 면 압축) > 상한에 닿으면 꼬리 줄
     * 받는 쪽 연결이 끊기면 훑기를 멈추고 IOException 을 그대로 던짐
     */
    public LogDownloadResult writeDownload(LogSearchCondition requestedCondition, OutputStream outputStream,
                                           boolean isGzip) throws IOException {
        LogSearchCondition condition = toClampedCondition(requestedCondition);
        OutputStream targetStream = isGzip ? new GZIPOutputStream(outputStream) : outputStream;
        Writer writer = new BufferedWriter(new OutputStreamWriter(targetStream, StandardCharsets.UTF_8));
        writer.write(String.format(DOWNLOAD_HEADER_FORMAT, condition.from(), condition.to(),
                condition.minimumSeverity(), condition.instance() == null ? "all" : condition.instance()));
        DownloadWriter downloadWriter = new DownloadWriter(writer);
        LogScanResult scanResult = logFileReader.scan(condition, MAXIMUM_SCANNED_LINE_COUNT, downloadWriter::write);
        downloadWriter.throwIfFailed();
        if (downloadWriter.isTruncated()) {
            writer.write(String.format(DOWNLOAD_TRUNCATED_LINE));
        }
        if (scanResult.isScanLimitReached()) {
            writer.write(String.format(DOWNLOAD_SCAN_LIMIT_LINE));
        }
        writer.flush();
        if (targetStream instanceof GZIPOutputStream gzipStream) {
            gzipStream.finish();
        }
        return new LogDownloadResult(downloadWriter.writtenEntryCount(), downloadWriter.isTruncated(),
                condition != requestedCondition);
    }

    // 기간 확인 (끝이 시작보다 앞서면 끝 1시간 전부터, 7일 넘으면 끝 기준 7일): 바꾸지 않으면 같은 객체
    private static LogSearchCondition toClampedCondition(LogSearchCondition condition) {
        Instant earliestFrom = condition.to().minus(MAXIMUM_SEARCH_RANGE);
        if (!condition.from().isBefore(condition.to())) {
            return new LogSearchCondition(condition.to().minus(Duration.ofHours(1)), condition.to(),
                    condition.minimumSeverity(), condition.loggerKeyword(), condition.requestId(), condition.keyword(),
                    condition.instance());
        }
        if (condition.from().isBefore(earliestFrom)) {
            return new LogSearchCondition(earliestFrom, condition.to(), condition.minimumSeverity(),
                    condition.loggerKeyword(), condition.requestId(), condition.keyword(), condition.instance());
        }
        return condition;
    }

    private record CachedErrorCount(Instant countedAt, long errorCount) {
    }

    private record ErrorGroupKey(LogSeverity severity, String logger, String errorType, String messagePattern) {
        private static ErrorGroupKey of(LogFileEntry entry) {
            String message = entry.message() == null ? "" : entry.message();
            String messagePattern = TextTruncation.truncateKeepingSurrogatePairs(
                    DIGITS.matcher(message).replaceAll(DIGITS_REPLACEMENT), MAXIMUM_MESSAGE_PATTERN_LENGTH);
            return new ErrorGroupKey(entry.severity(), entry.logger(), entry.errorType(), messagePattern);
        }
    }

    private static final class ErrorGroupAccumulator {
        private long count;
        private Instant firstSeenAt;
        private LogFileEntry lastEntry;
        private final TreeSet<String> instances = new TreeSet<>();

        private void add(LogFileEntry entry) {
            count++;
            if (firstSeenAt == null || entry.timestamp().isBefore(firstSeenAt)) {
                firstSeenAt = entry.timestamp();
            }
            if (lastEntry == null || entry.timestamp().isAfter(lastEntry.timestamp())) {
                lastEntry = entry;
            }
            if (entry.instance() != null) {
                instances.add(entry.instance());
            }
        }

        private LogErrorGroup toGroup(ErrorGroupKey key) {
            return new LogErrorGroup(key.severity(), key.logger(), key.errorType(), key.messagePattern(), count,
                    firstSeenAt, lastEntry.timestamp(), instances, lastEntry.requestId(), lastEntry.message());
        }
    }

    // 항목 쓰기 (상한·쓰기 실패 시 false 로 훑기를 멈춤)
    private static final class DownloadWriter {
        private final Writer writer;
        private int writtenEntryCount;
        private boolean isTruncated;
        private IOException writeFailure;

        private DownloadWriter(Writer writer) {
            this.writer = writer;
        }

        private boolean write(LogFileEntry entry) {
            if (writtenEntryCount >= MAXIMUM_DOWNLOAD_ENTRY_COUNT) {
                isTruncated = true;
                return false;
            }
            try {
                writer.write(entry.toDownloadText());
                writtenEntryCount++;
                return true;
            } catch (IOException exception) {
                writeFailure = exception;
                return false;
            }
        }

        private void throwIfFailed() throws IOException {
            if (writeFailure != null) {
                throw writeFailure;
            }
        }

        private int writtenEntryCount() {
            return writtenEntryCount;
        }

        private boolean isTruncated() {
            return isTruncated;
        }
    }
}
