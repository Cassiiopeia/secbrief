package kr.suhsaechan.secbrief.common.logging;

import ch.qos.logback.classic.pattern.ThrowableProxyConverter;
import ch.qos.logback.classic.spi.IThrowableProxy;

/**
 * 로그 패턴 %maskedException{줄 수}: 스택 추적 > 민감값 가린 스택 추적 (예외 메시지에 키·토큰이 섞여도 가림)
 */
public class MaskedThrowableConverter extends ThrowableProxyConverter {

    @Override
    protected String throwableProxyToString(IThrowableProxy throwableProxy) {
        return SensitiveLogMasker.mask(super.throwableProxyToString(throwableProxy));
    }
}
