package kr.suhsaechan.secbrief.operation.alert.webpush;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 웹 알림 1건 보내기: 내용 암호화(RFC 8291) > VAPID 서명(RFC 8292) > 구독 주소로 POST > 결과 3개
 * 로그에는 구독 주소를 넣지 않음 (호스트만)
 */
@Slf4j
@Component
public class WebPushSender {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    // 푸시 서비스 보관 시간 (1일: 브라우저가 꺼져 있어도 켜지면 받음), 긴급도 (전원 절약 모드에서도 전달)
    private static final String TIME_TO_LIVE_SECONDS = "86400";
    private static final String URGENCY_HIGH = "high";
    private static final int HTTP_NOT_FOUND = 404;
    private static final int HTTP_GONE = 410;

    private final WebPushProperties webPushProperties;
    private final Clock clock;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    public WebPushSender(WebPushProperties webPushProperties, Clock clock) {
        this.webPushProperties = webPushProperties;
        this.clock = clock;
    }

    /**
     * payloadJson: 4KB 미만 JSON (알림 제목·내용·열 주소), 구독 값이 틀리면 FAILED
     */
    public WebPushSendResult send(WebPushSubscriptionTarget target, String payloadJson, VapidKeyPair vapidKeyPair) {
        String endpointHost = toEndpointHost(target.endpoint());
        try {
            byte[] body = WebPushPayloadEncryptor.encrypt(payloadJson.getBytes(StandardCharsets.UTF_8),
                    WebPushKeyCodec.fromBase64Url(target.p256dhKey()), WebPushKeyCodec.fromBase64Url(target.authSecret()));
            HttpRequest request = HttpRequest.newBuilder(URI.create(target.endpoint()))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Content-Type", "application/octet-stream")
                    .header("Content-Encoding", "aes128gcm")
                    .header("TTL", TIME_TO_LIVE_SECONDS)
                    .header("Urgency", URGENCY_HIGH)
                    .header("Authorization", VapidTokenSigner.createAuthorizationHeader(target.endpoint(), vapidKeyPair,
                            webPushProperties.subject(), clock.instant()))
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build();
            int statusCode = httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (statusCode >= 200 && statusCode < 300) {
                return WebPushSendResult.DELIVERED;
            }
            log.warn("[operator alert] web push rejected {} : host={}", statusCode, endpointHost);
            return statusCode == HTTP_NOT_FOUND || statusCode == HTTP_GONE
                    ? WebPushSendResult.SUBSCRIPTION_GONE
                    : WebPushSendResult.FAILED;
        } catch (IllegalArgumentException exception) {
            // 저장한 구독 값(키·주소)을 읽지 못함
            log.warn("[operator alert] web push failed 400 : host={}, cause=invalid subscription", endpointHost);
            return WebPushSendResult.FAILED;
        } catch (IOException exception) {
            log.warn("[operator alert] web push failed 502 : host={}, cause={}", endpointHost,
                    exception.getClass().getSimpleName());
            return WebPushSendResult.FAILED;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return WebPushSendResult.FAILED;
        }
    }

    private static String toEndpointHost(String endpoint) {
        try {
            String host = URI.create(endpoint).getHost();
            return host == null ? "unknown" : host;
        } catch (IllegalArgumentException exception) {
            return "unknown";
        }
    }
}
