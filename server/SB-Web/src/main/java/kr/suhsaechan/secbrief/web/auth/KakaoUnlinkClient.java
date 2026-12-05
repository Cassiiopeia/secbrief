package kr.suhsaechan.secbrief.web.auth;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.application.account.KakaoUnlinker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 카카오 연결 끊기 (어드민 키): POST /v1/user/unlink, 회원번호 지정. 이미 끊긴 회원(-101)은 성공
 * 회원번호·어드민 키는 로그·예외 문구에 남기지 않음
 */
@Slf4j
@Component
public class KakaoUnlinkClient implements KakaoUnlinker {

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);
    private static final Pattern MEMBER_ID = Pattern.compile("\\d{1,19}");
    private static final String AUTHORIZATION_PREFIX = "KakaoAK ";
    private static final String FORM_PREFIX = "target_id_type=user_id&target_id=";
    // 카카오 오류 코드: 앱에 연결되지 않은 회원
    private static final int NOT_REGISTERED_USER_CODE = -101;

    private final KakaoAuthProperties properties;
    private final ObjectMapper objectMapper;
    // 리다이렉트를 따라가지 않음 (어드민 키 유출 방지)
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(REQUEST_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER).build();

    public KakaoUnlinkClient(KakaoAuthProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean isKakaoUnlinkConfigured() {
        return properties.hasAdminKey();
    }

    @Override
    public void unlink(String kakaoMemberId) {
        if (!MEMBER_ID.matcher(kakaoMemberId).matches()) {
            throw new IllegalArgumentException("invalid kakao member id");
        }
        HttpResponse<String> response = send(kakaoMemberId);
        if (response.statusCode() == 200) {
            return;
        }
        int errorCode = readErrorCode(response.body());
        if (errorCode == NOT_REGISTERED_USER_CODE) {
            return;
        }
        log.warn("[kakao unlink] rejected {} : code={}", response.statusCode(), errorCode);
        throw new IllegalStateException("kakao unlink rejected");
    }

    private HttpResponse<String> send(String kakaoMemberId) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(properties.unlinkUri()))
                .timeout(REQUEST_TIMEOUT)
                .header("Authorization", AUTHORIZATION_PREFIX + properties.adminKey().strip())
                .header("Content-Type", "application/x-www-form-urlencoded;charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(FORM_PREFIX + kakaoMemberId, StandardCharsets.UTF_8))
                .build();
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException exception) {
            throw new IllegalStateException("kakao unlink unreachable", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("kakao unlink interrupted", exception);
        }
    }

    // 오류 본문 {"msg":..., "code":-101} > code (읽지 못하면 0)
    private int readErrorCode(String body) {
        try {
            return objectMapper.readTree(body).path("code").asInt(0);
        } catch (JsonProcessingException exception) {
            return 0;
        }
    }
}
