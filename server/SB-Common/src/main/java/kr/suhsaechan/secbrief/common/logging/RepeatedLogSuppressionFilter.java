package kr.suhsaechan.secbrief.common.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.turbo.TurboFilter;
import ch.qos.logback.core.spi.FilterReply;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;
import kr.suhsaechan.secbrief.common.text.TextTruncation;
import org.slf4j.Marker;

/**
 * 같은 경고·오류 폭주 요약: 로거+메시지 틀이 같으면 구간(60초)마다 앞 5건만 남기고 나머지는 셈
 * 구간이 끝나면 "[log suppress] repeated" 요약 1줄 (같은 수준). INFO 이하는 거르지 않고 끝난 구간 훑기(1초 간격)만 함
 */
public class RepeatedLogSuppressionFilter extends TurboFilter {

    static final String SUMMARY_MESSAGE_FORMAT =
            "[log suppress] repeated : suppressed={}, windowSeconds={}, logger={}, message={}";
    // 틀 키 최대 개수 (넘으면 비움: 메모리 상한)
    static final int MAXIMUM_TRACKED_KEY_COUNT = 1_000;
    // 끝난 구간 훑기 최소 간격 (1초)
    private static final long SWEEP_INTERVAL_MILLISECONDS = 1_000;
    // 요약 줄의 메시지 틀 최대 길이
    private static final int MAXIMUM_SUMMARY_FORMAT_LENGTH = 200;

    private int allowedRepetitions = 5;
    private long windowMilliseconds = 60_000;
    private final LongSupplier currentTimeMilliseconds;
    private final Map<String, RepetitionWindow> windowByKey = new HashMap<>();
    // INFO 이하 호출이 잠금 없이 읽음 (훑을 때가 됐는지만 판단)
    private volatile long lastSweptAtMilliseconds;
    // 요약 줄을 남기는 동안은 다시 거르지 않음 (같은 스레드 재진입)
    private final ThreadLocal<Boolean> isWritingSummary = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public RepeatedLogSuppressionFilter() {
        this(System::currentTimeMillis);
    }

    RepeatedLogSuppressionFilter(LongSupplier currentTimeMilliseconds) {
        this.currentTimeMilliseconds = currentTimeMilliseconds;
    }

    public void setAllowedRepetitions(int allowedRepetitions) {
        this.allowedRepetitions = allowedRepetitions;
    }

    public void setWindowSeconds(int windowSeconds) {
        this.windowMilliseconds = windowSeconds * 1_000L;
    }

    @Override
    public FilterReply decide(Marker marker, Logger logger, Level level, String format, Object[] params, Throwable throwable) {
        if (!isStarted() || level == null || isWritingSummary.get()) {
            return FilterReply.NEUTRAL;
        }
        if (!level.isGreaterOrEqual(Level.WARN) || format == null) {
            writeSummariesOfFinishedWindows();
            return FilterReply.NEUTRAL;
        }
        List<PendingSummary> pendingSummaries = new ArrayList<>();
        FilterReply reply = countRepetition(logger, level, format, pendingSummaries);
        writeSummaries(pendingSummaries);
        return reply;
    }

    // 같은 틀이 다시 안 와도 요약이 남게: 다른 로그 호출 때 끝난 구간을 훑음 (1초에 한 번, 그 사이는 잠금 없음)
    private void writeSummariesOfFinishedWindows() {
        if (currentTimeMilliseconds.getAsLong() - lastSweptAtMilliseconds < SWEEP_INTERVAL_MILLISECONDS) {
            return;
        }
        List<PendingSummary> pendingSummaries = new ArrayList<>();
        synchronized (this) {
            sweepFinishedWindows(currentTimeMilliseconds.getAsLong(), pendingSummaries);
        }
        writeSummaries(pendingSummaries);
    }

    // 구간 확인 > 셈 > 허용 수 넘으면 DENY (끝난 구간의 요약은 잠금 밖에서 남기도록 모아 둠)
    private synchronized FilterReply countRepetition(Logger logger, Level level, String format,
                                                    List<PendingSummary> pendingSummaries) {
        long now = currentTimeMilliseconds.getAsLong();
        sweepFinishedWindows(now, pendingSummaries);
        if (windowByKey.size() >= MAXIMUM_TRACKED_KEY_COUNT) {
            windowByKey.clear();
        }
        String key = logger.getName() + '|' + format;
        RepetitionWindow window = windowByKey.get(key);
        if (window == null || window.isFinished(now, windowMilliseconds)) {
            if (window != null && window.suppressedCount > 0) {
                pendingSummaries.add(new PendingSummary(window));
            }
            window = new RepetitionWindow(logger, level, format, now);
            windowByKey.put(key, window);
        }
        window.seenCount++;
        if (window.seenCount <= allowedRepetitions) {
            return FilterReply.NEUTRAL;
        }
        window.suppressedCount++;
        return FilterReply.DENY;
    }

    // 끝난 구간 정리 (억눌린 건이 있으면 요약 대상)
    private void sweepFinishedWindows(long now, List<PendingSummary> pendingSummaries) {
        if (now - lastSweptAtMilliseconds < SWEEP_INTERVAL_MILLISECONDS) {
            return;
        }
        lastSweptAtMilliseconds = now;
        Iterator<RepetitionWindow> windowIterator = windowByKey.values().iterator();
        while (windowIterator.hasNext()) {
            RepetitionWindow window = windowIterator.next();
            if (window.isFinished(now, windowMilliseconds)) {
                if (window.suppressedCount > 0) {
                    pendingSummaries.add(new PendingSummary(window));
                }
                windowIterator.remove();
            }
        }
    }

    private void writeSummaries(List<PendingSummary> pendingSummaries) {
        if (pendingSummaries.isEmpty()) {
            return;
        }
        isWritingSummary.set(Boolean.TRUE);
        try {
            for (PendingSummary pendingSummary : pendingSummaries) {
                pendingSummary.write(windowMilliseconds / 1_000);
            }
        } finally {
            isWritingSummary.set(Boolean.FALSE);
        }
    }

    private static final class RepetitionWindow {
        private final Logger logger;
        private final Level level;
        private final String format;
        private final long startedAtMilliseconds;
        private int seenCount;
        private int suppressedCount;

        private RepetitionWindow(Logger logger, Level level, String format, long startedAtMilliseconds) {
            this.logger = logger;
            this.level = level;
            this.format = format;
            this.startedAtMilliseconds = startedAtMilliseconds;
        }

        private boolean isFinished(long now, long windowMilliseconds) {
            return now - startedAtMilliseconds >= windowMilliseconds;
        }
    }

    private record PendingSummary(Logger logger, Level level, String format, int suppressedCount) {
        private PendingSummary(RepetitionWindow window) {
            this(window.logger, window.level, window.format, window.suppressedCount);
        }

        private void write(long windowSeconds) {
            String shortFormat = TextTruncation.truncateKeepingSurrogatePairs(format, MAXIMUM_SUMMARY_FORMAT_LENGTH);
            Object[] summaryArguments = {suppressedCount, windowSeconds, logger.getName(), shortFormat};
            if (level.isGreaterOrEqual(Level.ERROR)) {
                logger.error(SUMMARY_MESSAGE_FORMAT, summaryArguments);
            } else {
                logger.warn(SUMMARY_MESSAGE_FORMAT, summaryArguments);
            }
        }
    }
}
