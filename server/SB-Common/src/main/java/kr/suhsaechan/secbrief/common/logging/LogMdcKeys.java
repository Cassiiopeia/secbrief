package kr.suhsaechan.secbrief.common.logging;

/**
 * 로그 MDC 키 단일 지점 (logback-spring.xml 패턴, 파일 JSON 필드, 요청 id 필터가 같은 이름을 씀)
 */
public final class LogMdcKeys {

    // 요청 1건 추적 id (X-Request-Id 헤더 값, 없으면 서버가 만듦)
    public static final String REQUEST_ID = "requestId";

    private LogMdcKeys() {
    }
}
