package kr.suhsaechan.secbrief.application.health;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 판정 1회 안에서만 쓰는 공용 재료 보관 (같은 재료를 쓰는 감시 항목이 조회를 한 번만 하게, 다음 판정은 새로 읽음)
 */
public final class HealthCheckTickCache {

    private final Map<String, Object> valueByKey = new ConcurrentHashMap<>();

    /** key 로 이미 읽은 값, 없으면 loader 로 읽어 보관 (값 형은 key 마다 같아야 함) */
    @SuppressWarnings("unchecked")
    public <T> T computeIfAbsent(String key, Supplier<T> loader) {
        return (T) valueByKey.computeIfAbsent(key, ignoredKey -> loader.get());
    }
}
