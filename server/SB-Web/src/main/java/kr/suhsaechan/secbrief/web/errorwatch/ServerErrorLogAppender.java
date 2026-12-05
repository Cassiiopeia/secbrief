package kr.suhsaechan.secbrief.web.errorwatch;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.AppenderBase;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.Arrays;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorCounter;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorKind;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorLogSummary;
import lombok.RequiredArgsConstructor;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * ERROR 로그 세기: 루트 로거에 붙는 appender > (로거 이름, 메시지 틀 + 예외 종류 + 우리 코드 위치) 건수
 * 치환 전 메시지 틀만 읽음 (인자 값·예외 문구 저장 안 함)
 */
@Component
@RequiredArgsConstructor
public class ServerErrorLogAppender {

    private static final String OWN_PACKAGE_PREFIX = "kr.suhsaechan.secbrief";

    private final ServerErrorCounter serverErrorCounter;
    private AppenderBase<ILoggingEvent> appender;

    @PostConstruct
    void attach() {
        LoggerContext loggerContext = (LoggerContext) LoggerFactory.getILoggerFactory();
        appender = new AppenderBase<>() {
            @Override
            protected void append(ILoggingEvent event) {
                if (event.getLevel().isGreaterOrEqual(Level.ERROR)) {
                    serverErrorCounter.record(ServerErrorKind.ERROR_LOG, toSimpleName(event.getLoggerName()), toSummary(event));
                }
            }
        };
        appender.setContext(loggerContext);
        appender.setName("serverErrorWatch");
        appender.start();
        loggerContext.getLogger(Logger.ROOT_LOGGER_NAME).addAppender(appender);
    }

    @PreDestroy
    void detach() {
        ((LoggerContext) LoggerFactory.getILoggerFactory()).getLogger(Logger.ROOT_LOGGER_NAME).detachAppender(appender);
        appender.stop();
    }

    static String toSummary(ILoggingEvent event) {
        IThrowableProxy throwable = event.getThrowableProxy();
        if (throwable == null) {
            return event.getMessage();
        }
        // 예외 종류 + 우리 코드의 첫 위치
        String location = Arrays.stream(throwable.getStackTraceElementProxyArray())
                .map(proxy -> proxy.getStackTraceElement())
                .filter(element -> element.getClassName().startsWith(OWN_PACKAGE_PREFIX))
                .findFirst()
                .map(element -> toSimpleName(element.getClassName()) + ":" + element.getLineNumber())
                .orElse(null);
        return ServerErrorLogSummary.ofThrowable(toSimpleName(throwable.getClassName()), location, event.getMessage());
    }

    private static String toSimpleName(String qualifiedName) {
        return qualifiedName.substring(qualifiedName.lastIndexOf('.') + 1);
    }
}
