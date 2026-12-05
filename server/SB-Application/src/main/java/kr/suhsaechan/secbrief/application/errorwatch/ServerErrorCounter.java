package kr.suhsaechan.secbrief.application.errorwatch;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 서버 오류 메모리 카운터: 로그·요청 경로에서는 더하기만, 저장은 ServerErrorFlushService 가 주기적으로
 * 칸 수 상한을 넘으면 새 종류는 버림 (오류 폭주 때 메모리 보호)
 */
@Component
@RequiredArgsConstructor
public class ServerErrorCounter {

    // 저장 전까지 쌓아 두는 칸 수 상한
    private static final int MAXIMUM_PENDING_KEY_COUNT = 500;
    private static final long BUCKET_SECONDS = 600;
    // DB 열 길이 (server_error_bucket.origin, summary)
    private static final int MAXIMUM_ORIGIN_LENGTH = 150;
    private static final int MAXIMUM_SUMMARY_LENGTH = 300;

    private final Map<ServerErrorKey, Long> pendingCountByKey = new ConcurrentHashMap<>();
    private final Clock clock;

    public void record(ServerErrorKind kind, String origin, String summary) {
        ServerErrorKey key = new ServerErrorKey(toBucketStart(clock.instant()), kind,
                clean(origin, MAXIMUM_ORIGIN_LENGTH), clean(summary, MAXIMUM_SUMMARY_LENGTH));
        if (pendingCountByKey.size() >= MAXIMUM_PENDING_KEY_COUNT && !pendingCountByKey.containsKey(key)) {
            return;
        }
        pendingCountByKey.merge(key, 1L, Long::sum);
    }

    /** 쌓인 건수를 꺼내고 비움 */
    public Map<ServerErrorKey, Long> drain() {
        Map<ServerErrorKey, Long> drainedCountByKey = new HashMap<>();
        pendingCountByKey.keySet().forEach(key -> {
            Long count = pendingCountByKey.remove(key);
            if (count != null) {
                drainedCountByKey.put(key, count);
            }
        });
        return drainedCountByKey;
    }

    /** 저장 실패한 건수 되돌리기 */
    public void restore(ServerErrorKey key, long count) {
        pendingCountByKey.merge(key, count, Long::sum);
    }

    private static Instant toBucketStart(Instant instant) {
        return Instant.ofEpochSecond(instant.getEpochSecond() / BUCKET_SECONDS * BUCKET_SECONDS);
    }

    // 제어문자 > 공백, 길이 제한
    private static String clean(String text, int maximumLength) {
        String cleaned = text == null ? "" : text.replaceAll("\\p{Cntrl}", " ").strip();
        return cleaned.length() <= maximumLength ? cleaned : cleaned.substring(0, maximumLength);
    }
}
