package kr.suhsaechan.secbrief.web.controller;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.ratelimit.ClientAddressLogText;
import kr.suhsaechan.secbrief.common.ratelimit.MinuteWindowRateLimit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 제보 접수(인증 없음) 접속 주소당 1시간 20번 > FEEDBACK_RATE_LIMITED (429)
 * 설치 식별값은 바꿔 보낼 수 있어, 주소 1곳이 서버 전체 1시간 상한을 다 쓰지 못하게 먼저 거름 (#358)
 */
@Slf4j
@Component
public class FeedbackClientRateLimiter {

    static final int PER_CLIENT_HOURLY_LIMIT = 20;

    private final MinuteWindowRateLimit rateLimit;

    public FeedbackClientRateLimiter(Clock clock) {
        // 서버 전체 상한은 DB 기준 FeedbackRateLimiter 가 담당
        this.rateLimit = new MinuteWindowRateLimit(PER_CLIENT_HOURLY_LIMIT, Integer.MAX_VALUE, clock, ChronoUnit.HOURS);
    }

    public void requireAllowed(String clientAddress) {
        rateLimit.countAndFindExceededLimit(clientAddress).ifPresent(exceededLimit -> {
            log.info("[feedback submit] rejected 429 : client hourly, client={}",
                    ClientAddressLogText.toLogText(clientAddress));
            throw new CustomException(ErrorCode.FEEDBACK_RATE_LIMITED, "client hourly");
        });
    }
}
