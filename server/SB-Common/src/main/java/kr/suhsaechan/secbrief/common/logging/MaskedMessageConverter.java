package kr.suhsaechan.secbrief.common.logging;

import ch.qos.logback.classic.pattern.ClassicConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

/**
 * 로그 패턴 %maskedMessage: 완성된 메시지 > 민감값 가린 메시지 (logback-spring.xml conversionRule)
 */
public class MaskedMessageConverter extends ClassicConverter {

    @Override
    public String convert(ILoggingEvent event) {
        return SensitiveLogMasker.mask(event.getFormattedMessage());
    }
}
