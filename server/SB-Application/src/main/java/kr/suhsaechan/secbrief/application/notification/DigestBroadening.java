package kr.suhsaechan.secbrief.application.notification;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 아침 요약 넓히기 (#410): 긴급 아닌 분야·생태계 글은 주요가 아니어도 요약에, 제품은 맞는 글 없는 날 그 분야 주요 글 1건
 * secbrief.push.broadened-digest-enabled=false 면 예전 동작
 */
@Component
public class DigestBroadening {

    // 제품 관심의 대신 글을 고르는 수집 시각 범위 (24시간: 하루 1번 요약이라 그 사이 새 글만)
    static final Duration FALLBACK_LOOKBACK_DURATION = Duration.ofHours(24);

    private final boolean isEnabled;

    public DigestBroadening(@Value("${secbrief.push.broadened-digest-enabled}") boolean isEnabled) {
        this.isEnabled = isEnabled;
    }

    public boolean isEnabled() {
        return isEnabled;
    }
}
