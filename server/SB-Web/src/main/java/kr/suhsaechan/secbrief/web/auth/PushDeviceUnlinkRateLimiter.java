package kr.suhsaechan.secbrief.web.auth;

import java.time.Clock;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.ratelimit.ClientAddressLogText;
import kr.suhsaechan.secbrief.common.ratelimit.MinuteWindowRateLimit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 푸시 기기 연결 해제(인증 없음) 속도 제한 2개: 접속 주소당 1분 20번, 서버 전체 1분 600번 > AUTH_RATE_LIMITED (429)
 */
@Slf4j
@Component
public class PushDeviceUnlinkRateLimiter {

    static final int PER_CLIENT_MINUTE_LIMIT = 20;
    static final int GLOBAL_MINUTE_LIMIT = 600;

    private final MinuteWindowRateLimit rateLimit;

    public PushDeviceUnlinkRateLimiter(Clock clock) {
        this.rateLimit = new MinuteWindowRateLimit(PER_CLIENT_MINUTE_LIMIT, GLOBAL_MINUTE_LIMIT, clock);
    }

    public void requireAllowed(String clientAddress) {
        rateLimit.countAndFindExceededLimit(clientAddress).ifPresent(exceededLimit -> {
            log.info("[push device unlink] rejected 429 : limit={}, client={}", exceededLimit,
                    ClientAddressLogText.toLogText(clientAddress));
            throw new CustomException(ErrorCode.AUTH_RATE_LIMITED, exceededLimit);
        });
    }
}
