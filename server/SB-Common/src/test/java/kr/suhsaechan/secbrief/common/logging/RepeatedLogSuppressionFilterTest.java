package kr.suhsaechan.secbrief.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 같은 경고 폭주 요약: 구간 안 앞 N건만 > 구간이 끝나면 억눌린 건수 요약 1줄, INFO 는 거르지 않음
 */
class RepeatedLogSuppressionFilterTest {

    private static final int ALLOWED_REPETITIONS = 3;
    private static final int WINDOW_SECONDS = 60;

    private final AtomicLong nowMilliseconds = new AtomicLong(1_000_000);
    private Logger logger;
    private ListAppender<ILoggingEvent> listAppender;

    @BeforeEach
    void setUpLoggerContext() {
        LoggerContext loggerContext = new LoggerContext();
        RepeatedLogSuppressionFilter suppressionFilter = new RepeatedLogSuppressionFilter(nowMilliseconds::get);
        suppressionFilter.setAllowedRepetitions(ALLOWED_REPETITIONS);
        suppressionFilter.setWindowSeconds(WINDOW_SECONDS);
        suppressionFilter.setContext(loggerContext);
        suppressionFilter.start();
        loggerContext.addTurboFilter(suppressionFilter);
        listAppender = new ListAppender<>();
        listAppender.setContext(loggerContext);
        listAppender.start();
        logger = loggerContext.getLogger("test.repeated");
        logger.addAppender(listAppender);
    }

    @Test
    void keepsFirstRepetitionsAndSummarizesTheRestAfterWindow() {
        for (int index = 0; index < 10; index++) {
            logger.warn("[test] rejected 404 : id={}", index);
        }
        assertThat(listAppender.list).hasSize(ALLOWED_REPETITIONS);

        nowMilliseconds.addAndGet(WINDOW_SECONDS * 1_000L);
        logger.info("[test] other line");

        assertThat(listAppender.list).extracting(ILoggingEvent::getFormattedMessage)
                .anyMatch(message -> message.startsWith("[log suppress] repeated : suppressed=7, windowSeconds=60"))
                .contains("[test] other line");
    }

    @Test
    void doesNotFilterInfoLines() {
        for (int index = 0; index < 10; index++) {
            logger.info("[test] processed : count={}", index);
        }
        assertThat(listAppender.list).hasSize(10);
    }

    @Test
    void countsDifferentFormatsSeparately() {
        for (int index = 0; index < 5; index++) {
            logger.error("[test] failed A");
            logger.error("[test] failed B");
        }
        assertThat(listAppender.list).hasSize(ALLOWED_REPETITIONS * 2);
    }
}
