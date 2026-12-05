package kr.suhsaechan.secbrief.web.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.function.IntFunction;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/**
 * 카카오 로그인 API 속도 제한 키 (실제 Tomcat): 내부 프록시가 붙인 접속 주소 기준, 요청자가 앞에 넣은 X-Forwarded-For 는 무시
 * 모양: "요청자가 넣은 값, 실제 접속 주소(DSM), 내부 프록시(Traefik 이 본 주소)"
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class KakaoClientAddressRateLimitTest extends PostgresContainerTestSupport {

    // 분이 바뀌어도 한 번은 상한에 닿는 횟수
    private static final int ATTEMPT_COUNT = KakaoTokenExchangeRateLimiter.PER_CLIENT_MINUTE_LIMIT * 2 + 1;
    private static final int TOO_MANY_REQUESTS = 429;

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    void countsByProxyReportedAddressNotBySpoofedHeader() throws Exception {
        assertThat(isLimitReached(attempt -> "198.51.100." + attempt + ", 203.0.113.50, 172.18.0.1")).isTrue();
        // 다른 실제 주소는 따로 셈 (카카오 설정이 없어 503)
        assertThat(requestNonce("203.0.113.50, 203.0.113.51, 172.18.0.1")).isNotEqualTo(TOO_MANY_REQUESTS);
    }

    @Test
    void treatsPrivateLanAddressAsClientNotAsProxy() throws Exception {
        // LAN 에서 프록시 포트로 바로 붙어 앞에 값을 꾸민 경우
        assertThat(isLimitReached(attempt -> "198.51.100." + attempt + ", 192.168.0.77, 172.18.0.1")).isTrue();
    }

    @Test
    void trustsProductionTraefikNetworkAsProxy() throws Exception {
        assertThat(isLimitReached(attempt -> "198.51.100." + attempt + ", 203.0.113.60, 192.168.32.1")).isTrue();
        // 운영 프록시 대역 뒤의 다른 주소는 따로 셈
        assertThat(requestNonce("203.0.113.61, 192.168.47.254")).isNotEqualTo(TOO_MANY_REQUESTS);
    }

    @Test
    void limitsPushDeviceUnlinkPerClient() throws Exception {
        boolean isLimited = false;
        for (int attempt = 1; attempt <= ATTEMPT_COUNT && !isLimited; attempt++) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/push-devices/unlink"))
                    .header("X-Forwarded-For", "203.0.113.90, 172.18.0.1")
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"pushToken\":\"ExponentPushToken[none]\",\"unlinkKey\":\"x\"}"))
                    .build();
            isLimited = httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == TOO_MANY_REQUESTS;
        }
        assertThat(isLimited).isTrue();
    }

    private boolean isLimitReached(IntFunction<String> forwardedForByAttempt) throws Exception {
        for (int attempt = 1; attempt <= ATTEMPT_COUNT; attempt++) {
            if (requestNonce(forwardedForByAttempt.apply(attempt)) == TOO_MANY_REQUESTS) {
                return true;
            }
        }
        return false;
    }

    private int requestNonce(String forwardedFor) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/auth/kakao/nonce"))
                .header("X-Forwarded-For", forwardedFor)
                .POST(HttpRequest.BodyPublishers.noBody()).build();
        return httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
