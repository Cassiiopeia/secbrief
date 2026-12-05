package kr.suhsaechan.secbrief.application.reaction;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.reaction.ArticleLikeOwner;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 좋아요 속도 제한 2개 (메모리, 분 단위 칸): 주인당 1분 30번, 서버 전체 1분 600번 > REACTION_RATE_LIMITED (429)
 * 누르기·풀기 모두 셈 (상태 조회는 세지 않음). 서버 2대면 대마다 따로 셈 (부풀리기 막기 용도라 충분)
 */
@Component
@RequiredArgsConstructor
public class ArticleLikeRateLimiter {

    static final int PER_OWNER_MINUTE_LIMIT = 30;
    static final int GLOBAL_MINUTE_LIMIT = 600;

    private final Map<String, AtomicInteger> countByOwnerKey = new ConcurrentHashMap<>();
    private final AtomicInteger globalCount = new AtomicInteger();
    private final ApiUsageCounter apiUsageCounter;
    private final Clock clock;
    // 지금 세는 분 (바뀌면 칸을 비움)
    private volatile Instant currentMinute = Instant.EPOCH;

    public void requireAllowed(ArticleLikeOwner owner) {
        resetWhenMinutePassed();
        int ownerCount = countByOwnerKey.computeIfAbsent(owner.toRateLimitKey(), key -> new AtomicInteger()).incrementAndGet();
        int totalCount = globalCount.incrementAndGet();
        if (ownerCount > PER_OWNER_MINUTE_LIMIT || totalCount > GLOBAL_MINUTE_LIMIT) {
            apiUsageCounter.increment(ApiUsageGroup.REACTION_RATE_LIMITED);
            throw new CustomException(ErrorCode.REACTION_RATE_LIMITED,
                    ownerCount > PER_OWNER_MINUTE_LIMIT ? "owner minute" : "global minute");
        }
    }

    private void resetWhenMinutePassed() {
        Instant nowMinute = clock.instant().truncatedTo(ChronoUnit.MINUTES);
        if (!nowMinute.equals(currentMinute)) {
            synchronized (this) {
                if (!nowMinute.equals(currentMinute)) {
                    countByOwnerKey.clear();
                    globalCount.set(0);
                    currentMinute = nowMinute;
                }
            }
        }
    }
}
