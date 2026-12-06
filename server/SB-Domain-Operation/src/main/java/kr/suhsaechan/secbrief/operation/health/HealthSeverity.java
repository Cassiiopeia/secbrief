package kr.suhsaechan.secbrief.operation.health;

/**
 * 감지 심각도 3개: NOTICE 참고(화면 표시만, 확인할 일·알림 제외), WARNING 주의, CRITICAL 심각 (알림 제목·배지 색)
 */
public enum HealthSeverity {
    NOTICE,
    WARNING,
    CRITICAL
}
