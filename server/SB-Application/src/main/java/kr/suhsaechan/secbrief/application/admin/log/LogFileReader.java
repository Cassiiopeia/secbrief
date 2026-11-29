package kr.suhsaechan.secbrief.application.admin.log;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import kr.suhsaechan.secbrief.common.json.JsonSupport;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 파일 로그 읽기: {로그 폴더}/{인스턴스}/secbrief.log + secbrief.yyyy-MM-dd.N.log.gz 를 한 줄씩 (전체를 메모리에 올리지 않음)
 * 기간 밖 파일은 이름 날짜·마지막 수정 시각으로 건너뜀. 줄 수 상한에 닿으면 멈춤
 */
@Slf4j
@Component
public class LogFileReader {

    // 인스턴스 폴더 이름 (blue, green, local 등): 이 형식만 읽음 (경로 이동 차단)
    private static final Pattern INSTANCE_NAME = Pattern.compile("[a-z0-9-]{1,32}");
    // 쓰는 중 파일 secbrief.log, 넘긴 파일 secbrief.2026-11-29.0.log.gz (logback-spring.xml fileNamePattern)
    private static final String ACTIVE_FILE_NAME = "secbrief.log";
    private static final Pattern ROLLED_FILE_NAME = Pattern.compile("secbrief\\.(\\d{4}-\\d{2}-\\d{2})\\.(\\d+)\\.log(\\.gz)?");
    private static final String GZIP_EXTENSION = ".gz";
    private static final ZoneId LOG_ZONE = ZoneId.of("Asia/Seoul");

    private final Path logDirectory;
    private final String currentInstance;

    public LogFileReader(@Value("${secbrief.logging.directory}") String logDirectory,
                         @Value("${secbrief.logging.instance}") String currentInstance) {
        this.logDirectory = Path.of(logDirectory).toAbsolutePath().normalize();
        this.currentInstance = currentInstance;
    }

    /** 지금 이 서버의 인스턴스 이름 */
    public String currentInstance() {
        return currentInstance;
    }

    /** 로그 폴더 아래 인스턴스 이름 목록 (이름순, 폴더가 없으면 빈 목록) */
    public List<String> findInstanceNames() {
        if (!Files.isDirectory(logDirectory)) {
            return List.of();
        }
        try (Stream<Path> children = Files.list(logDirectory)) {
            return children.filter(Files::isDirectory)
                    .map(child -> child.getFileName().toString())
                    .filter(this::isInstanceName)
                    .sorted()
                    .toList();
        } catch (IOException exception) {
            log.warn("[admin log] failed 500 : list instances, cause={}", exception.getClass().getSimpleName());
            return List.of();
        }
    }

    public boolean isInstanceName(String instanceName) {
        return instanceName != null && INSTANCE_NAME.matcher(instanceName).matches();
    }

    /**
     * 조건에 맞는 항목을 파일 순서(인스턴스별 오래된 것부터)로 넘김: 받는 쪽이 false 를 돌려주면 멈춤
     * 읽기 순서: 인스턴스 이름순 > 넘긴 파일 날짜·번호순 > 쓰는 중 파일
     */
    public LogScanResult scan(LogSearchCondition condition, long maximumScannedLineCount,
                              Predicate<LogFileEntry> entryConsumer) {
        LogScanCounter scanCounter = new LogScanCounter(maximumScannedLineCount);
        for (String instanceName : toTargetInstances(condition.instance())) {
            for (Path logFile : findFilesWithinRange(instanceName, condition)) {
                if (!scanFile(logFile, condition, scanCounter, entryConsumer)) {
                    return scanCounter.toResult();
                }
            }
        }
        return scanCounter.toResult();
    }

    private List<String> toTargetInstances(String instanceName) {
        List<String> instanceNames = findInstanceNames();
        return instanceName == null ? instanceNames : instanceNames.stream().filter(instanceName::equals).toList();
    }

    // 기간과 겹칠 수 있는 파일만: 마지막 수정이 from 보다 앞이면 제외, 넘긴 파일 날짜가 to 날짜보다 뒤면 제외
    private List<Path> findFilesWithinRange(String instanceName, LogSearchCondition condition) {
        Path instanceDirectory = logDirectory.resolve(instanceName);
        LocalDate toDate = condition.to().atZone(LOG_ZONE).toLocalDate();
        List<LogFileCandidate> candidates = new ArrayList<>();
        try (Stream<Path> children = Files.list(instanceDirectory)) {
            children.filter(Files::isRegularFile).forEach(child -> toCandidate(child).ifPresent(candidates::add));
        } catch (IOException exception) {
            log.warn("[admin log] failed 500 : list files, instance={}, cause={}", instanceName,
                    exception.getClass().getSimpleName());
            return List.of();
        }
        return candidates.stream()
                .filter(candidate -> candidate.rolledDate() == null || !candidate.rolledDate().isAfter(toDate))
                .filter(candidate -> !toLastModified(candidate.path()).isBefore(condition.from()))
                .sorted(LogFileCandidate.READ_ORDER)
                .map(LogFileCandidate::path)
                .toList();
    }

    private static Optional<LogFileCandidate> toCandidate(Path file) {
        String fileName = file.getFileName().toString();
        if (ACTIVE_FILE_NAME.equals(fileName)) {
            return Optional.of(new LogFileCandidate(file, null, Integer.MAX_VALUE));
        }
        Matcher rolledMatcher = ROLLED_FILE_NAME.matcher(fileName);
        if (!rolledMatcher.matches()) {
            return Optional.empty();
        }
        return Optional.of(new LogFileCandidate(file, LocalDate.parse(rolledMatcher.group(1)),
                Integer.parseInt(rolledMatcher.group(2))));
    }

    private static Instant toLastModified(Path file) {
        try {
            return Files.getLastModifiedTime(file).toInstant();
        } catch (IOException exception) {
            // 읽을 수 없으면 기간 안으로 보고 열어 봄 (열기 실패는 scanFile 이 경고만 남김)
            return Instant.MAX;
        }
    }

    // 파일 1개 한 줄씩: 줄 수 상한 > 빠른 거르기 > JSON 읽기 > 조건 확인 > 넘김 (계속 읽으면 true)
    private boolean scanFile(Path logFile, LogSearchCondition condition, LogScanCounter scanCounter,
                             Predicate<LogFileEntry> entryConsumer) {
        try (BufferedReader lineReader = openReader(logFile)) {
            String rawLine;
            while ((rawLine = lineReader.readLine()) != null) {
                if (!scanCounter.countLine()) {
                    return false;
                }
                if (!condition.isPossiblyMatchingRawLine(rawLine)) {
                    continue;
                }
                Optional<LogFileEntry> entry = parseLine(rawLine);
                if (entry.isPresent() && condition.isMatching(entry.get()) && !entryConsumer.test(entry.get())) {
                    scanCounter.markStoppedByConsumer();
                    return false;
                }
            }
            return true;
        } catch (IOException | UncheckedIOException exception) {
            log.warn("[admin log] failed 500 : read file={}, cause={}", logFile.getFileName(),
                    exception.getClass().getSimpleName());
            return true;
        }
    }

    private static BufferedReader openReader(Path logFile) throws IOException {
        InputStream fileStream = Files.newInputStream(logFile);
        if (logFile.getFileName().toString().endsWith(GZIP_EXTENSION)) {
            fileStream = new GZIPInputStream(fileStream);
        }
        return new BufferedReader(new InputStreamReader(fileStream, StandardCharsets.UTF_8));
    }

    // 깨진 줄(쓰는 중인 마지막 줄, JSON 이 아닌 줄)은 건너뜀
    private static Optional<LogFileEntry> parseLine(String rawLine) {
        if (rawLine.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonNode lineNode = JsonSupport.OBJECT_MAPPER.readTree(rawLine);
            return lineNode == null || !lineNode.isObject() ? Optional.empty() : LogFileEntry.fromJson(lineNode);
        } catch (JsonProcessingException exception) {
            return Optional.empty();
        }
    }

    // 넘긴 파일은 날짜·번호순, 쓰는 중 파일(rolledDate 없음)은 맨 뒤
    private record LogFileCandidate(Path path, LocalDate rolledDate, int rollIndex) {
        private static final Comparator<LogFileCandidate> READ_ORDER = Comparator
                .comparing(LogFileCandidate::rolledDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparingInt(LogFileCandidate::rollIndex);
    }

    private static final class LogScanCounter {
        private final long maximumScannedLineCount;
        private long scannedLineCount;
        private boolean isScanLimitReached;
        private boolean isStoppedByConsumer;

        private LogScanCounter(long maximumScannedLineCount) {
            this.maximumScannedLineCount = maximumScannedLineCount;
        }

        // 상한에 닿으면 false
        private boolean countLine() {
            if (scannedLineCount >= maximumScannedLineCount) {
                isScanLimitReached = true;
                return false;
            }
            scannedLineCount++;
            return true;
        }

        private void markStoppedByConsumer() {
            isStoppedByConsumer = true;
        }

        private LogScanResult toResult() {
            return new LogScanResult(scannedLineCount, isScanLimitReached, isStoppedByConsumer);
        }
    }
}
