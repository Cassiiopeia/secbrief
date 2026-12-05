package kr.suhsaechan.secbrief.application.operatoralert;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 관제소 채널: 토큰 헤더·본문 규격, 202 만 성공, 토큰 없으면 받는 곳 없음
 */
class ControlTowerOperatorAlertChannelTest {

    private static final OperatorAlertMessage MESSAGE =
            new OperatorAlertMessage("운영 이상 1건", "서버 5xx", "/admin/health", 1, OperatorAlertLevel.CRITICAL);

    private final AtomicReference<String> receivedBody = new AtomicReference<>();
    private final AtomicReference<String> receivedToken = new AtomicReference<>();
    private volatile int responseStatus = 202;
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/control/events", exchange -> {
            receivedToken.set(exchange.getRequestHeaders().getFirst("X-Control-Token"));
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(responseStatus, -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void sendsEventWithTokenAndCountsAcceptedOnly() {
        ControlTowerOperatorAlertChannel channel = channel("test-token");

        assertThat(channel.deliver(MESSAGE)).isEqualTo(new OperatorAlertDeliveryResult(1, 1, 0));
        assertThat(receivedToken.get()).isEqualTo("test-token");
        assertThat(receivedBody.get()).contains("\"project\":\"secbrief\"", "\"kind\":\"error\"",
                "\"severity\":\"critical\"", "https://example.com/admin/health", "dedupe_key");

        responseStatus = 401;
        assertThat(channel.deliver(MESSAGE)).isEqualTo(new OperatorAlertDeliveryResult(1, 0, 1));
    }

    @Test
    void withoutTokenHasNoRecipient() {
        assertThat(channel("").deliver(MESSAGE)).isEqualTo(OperatorAlertDeliveryResult.NO_RECIPIENT);
        assertThat(receivedBody.get()).isNull();
    }

    private ControlTowerOperatorAlertChannel channel(String token) {
        String eventsUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/control/events";
        return new ControlTowerOperatorAlertChannel(
                new ControlTowerProperties(eventsUrl, "secbrief", token, "https://example.com"),
                new ObjectMapper(), Clock.systemUTC());
    }
}
