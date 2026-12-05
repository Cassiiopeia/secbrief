package kr.suhsaechan.secbrief.application.reaction;

import java.time.Clock;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.ratelimit.MinuteWindowRateLimit;
import org.springframework.stereotype.Component;

/**
 * 좋아요 속도 제한 2개: 계정당 1분 20번, 서버 전체 1분 600번 > REACTION_RATE_LIMITED (429)
 * 누르기·풀기 모두 셈 (부풀리기 막기 용도)
 */
@Component
public class ArticleLikeRateLimiter {

    static final int PER_ACCOUNT_MINUTE_LIMIT = 20;
    static final int GLOBAL_MINUTE_LIMIT = 600;

    private final MinuteWindowRateLimit rateLimit;
    private final ApiUsageCounter apiUsageCounter;

    public ArticleLikeRateLimiter(ApiUsageCounter apiUsageCounter, Clock clock) {
        this.apiUsageCounter = apiUsageCounter;
        this.rateLimit = new MinuteWindowRateLimit(PER_ACCOUNT_MINUTE_LIMIT, GLOBAL_MINUTE_LIMIT, clock);
    }

    public void requireAllowed(long accountId) {
        rateLimit.countAndFindExceededLimit(String.valueOf(accountId)).ifPresent(exceededLimit -> {
            apiUsageCounter.increment(ApiUsageGroup.REACTION_RATE_LIMITED);
            throw new CustomException(ErrorCode.REACTION_RATE_LIMITED, exceededLimit);
        });
    }
}
