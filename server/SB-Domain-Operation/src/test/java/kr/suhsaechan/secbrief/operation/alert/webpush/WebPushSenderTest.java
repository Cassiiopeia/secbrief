package kr.suhsaechan.secbrief.operation.alert.webpush;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.security.KeyPair;
import java.security.SecureRandom;
import java.security.interfaces.ECPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 웹 알림 1건 보내기 (가짜 푸시 서비스): 요청 헤더(aes128gcm·TTL·VAPID), 결과 3개(2xx 접수, 404·410 구독 없어짐, 그 밖 실패)
 */
class WebPushSenderTest {

    private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");
    private static final int AUTH_SECRET_LENGTH = 16;

    private final AtomicInteger responseStatus = new AtomicInteger(201);
    private final Map<String, String> receivedHeaders = new ConcurrentHashMap<>();
    private HttpServer fakePushService;
    private WebPushSender webPushSender;
    private WebPushSubscriptionTarget target;

    @BeforeEach
    void startFakePushService() throws IOException {
        fakePushService = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        fakePushService.createContext("/push", exchange -> {
            exchange.getRequestHeaders().forEach((name, values) -> receivedHeaders.put(name.toLowerCase(), values.get(0)));
            receivedHeaders.put("body-length", String.valueOf(exchange.getRequestBody().readAllBytes().length));
            exchange.sendResponseHeaders(responseStatus.get(), -1);
            exchange.close();
        });
        fakePushService.start();
        webPushSender = new WebPushSender(new WebPushProperties(List.of("127.0.0.1"), true, "https://example.test/"),
                Clock.fixed(NOW, ZoneOffset.UTC));
        KeyPair browserKeyPair = WebPushKeyCodec.generateKeyPair();
        byte[] authSecret = new byte[AUTH_SECRET_LENGTH];
        new SecureRandom().nextBytes(authSecret);
        target = new WebPushSubscriptionTarget("http://127.0.0.1:" + fakePushService.getAddress().getPort() + "/push/device-1",
                WebPushKeyCodec.toBase64Url(WebPushKeyCodec.toUncompressedPublicKey((ECPublicKey) browserKeyPair.getPublic())),
                WebPushKeyCodec.toBase64Url(authSecret));
    }

    @AfterEach
    void stopFakePushService() {
        fakePushService.stop(0);
    }

    @Test
    void sendsEncryptedPayloadWithVapidHeaders() {
        VapidKeyPair vapidKeyPair = VapidKeyPair.generate();

        WebPushSendResult sendResult = webPushSender.send(target, "{\"title\":\"운영 이상 1건\"}", vapidKeyPair);

        assertThat(sendResult).isEqualTo(WebPushSendResult.DELIVERED);
        assertThat(receivedHeaders.get("content-encoding")).isEqualTo("aes128gcm");
        assertThat(receivedHeaders.get("ttl")).isEqualTo("86400");
        assertThat(receivedHeaders.get("authorization")).startsWith("vapid t=").endsWith("k=" + vapidKeyPair.publicKeyBase64Url());
        // 암호문: 머리(86바이트) + 내용 + 태그, 평문이 그대로 가지 않음
        assertThat(Integer.parseInt(receivedHeaders.get("body-length"))).isGreaterThan(86);
    }

    @Test
    void goneSubscriptionAndOtherFailuresAreDistinguished() {
        VapidKeyPair vapidKeyPair = VapidKeyPair.generate();

        responseStatus.set(410);
        assertThat(webPushSender.send(target, "{}", vapidKeyPair)).isEqualTo(WebPushSendResult.SUBSCRIPTION_GONE);
        responseStatus.set(404);
        assertThat(webPushSender.send(target, "{}", vapidKeyPair)).isEqualTo(WebPushSendResult.SUBSCRIPTION_GONE);
        responseStatus.set(429);
        assertThat(webPushSender.send(target, "{}", vapidKeyPair)).isEqualTo(WebPushSendResult.FAILED);
    }

    @Test
    void unreadableSubscriptionKeysFailWithoutSending() {
        WebPushSubscriptionTarget brokenTarget = new WebPushSubscriptionTarget(target.endpoint(), "not-a-key", target.authSecret());

        assertThat(webPushSender.send(brokenTarget, "{}", VapidKeyPair.generate())).isEqualTo(WebPushSendResult.FAILED);
        assertThat(receivedHeaders).isEmpty();
    }
}
