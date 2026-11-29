package kr.suhsaechan.secbrief.common.logging;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.CoreConstants;
import ch.qos.logback.core.LayoutBase;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonGenerator;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 파일 로그 1건 > JSON 한 줄: 관리자 로그 화면이 줄 단위로 읽어 거름 (스택 추적도 한 줄 안에)
 * 필드: ts, level, logger, thread, requestId, instance, message, errorType, exception (메시지·스택은 민감값 가림)
 */
public class JsonLineLogLayout extends LayoutBase<ILoggingEvent> {

    // 스택 추적 최대 줄 수 (그 아래는 생략, 파일 크기 상한)
    private static final String MAXIMUM_STACK_TRACE_LINE_COUNT = "40";
    private static final JsonFactory JSON_FACTORY = new JsonFactory();
    // ts 형식: 2026-11-29T21:39:51.586+09:00 (관리자 화면 LogFileEntry 가 같은 형식으로 읽음)
    private static final DateTimeFormatter TIMESTAMP_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX").withZone(ZoneId.of("Asia/Seoul"));

    // 블루그린 색 (blue, green) 또는 local: logback-spring.xml 이 넣음
    private String instance = "local";
    private final MaskedThrowableConverter throwableConverter = new MaskedThrowableConverter();

    public void setInstance(String instance) {
        this.instance = instance;
    }

    @Override
    public void start() {
        throwableConverter.setContext(getContext());
        throwableConverter.setOptionList(List.of(MAXIMUM_STACK_TRACE_LINE_COUNT));
        throwableConverter.start();
        super.start();
    }

    @Override
    public String doLayout(ILoggingEvent event) {
        StringWriter lineWriter = new StringWriter(256);
        try (JsonGenerator generator = JSON_FACTORY.createGenerator(lineWriter)) {
            generator.writeStartObject();
            generator.writeStringField("ts", TIMESTAMP_FORMATTER.format(Instant.ofEpochMilli(event.getTimeStamp())));
            generator.writeStringField("level", event.getLevel().toString());
            generator.writeStringField("logger", event.getLoggerName());
            generator.writeStringField("thread", event.getThreadName());
            writeOptionalField(generator, "requestId", event.getMDCPropertyMap().get(LogMdcKeys.REQUEST_ID));
            generator.writeStringField("instance", instance);
            generator.writeStringField("message", SensitiveLogMasker.mask(event.getFormattedMessage()));
            writeException(generator, event);
            generator.writeEndObject();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return lineWriter.append(CoreConstants.LINE_SEPARATOR).toString();
    }

    // 예외 있으면 가장 바깥 예외 클래스 이름 + 가린 스택 추적
    private void writeException(JsonGenerator generator, ILoggingEvent event) throws IOException {
        IThrowableProxy throwableProxy = event.getThrowableProxy();
        if (throwableProxy == null) {
            return;
        }
        generator.writeStringField("errorType", throwableProxy.getClassName());
        generator.writeStringField("exception", throwableConverter.convert(event).stripTrailing());
    }

    private static void writeOptionalField(JsonGenerator generator, String fieldName, String value) throws IOException {
        if (value != null && !value.isEmpty()) {
            generator.writeStringField(fieldName, value);
        }
    }
}
