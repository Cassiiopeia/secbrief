package kr.suhsaechan.secbrief.web.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 카카오 연결 끊기 호출: 요청 모양, 성공, 이미 끊긴 회원, 거절, 설정 없음
 */
class KakaoUnlinkClientTest {

    private final List<String> requests = new ArrayList<>();
    private HttpServer server;
    private int responseStatus = 200;
    private String responseBody = "{\"id\":12345}";

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/user/unlink", exchange -> {
            requests.add(exchange.getRequestMethod() + " " + exchange.getRequestHeaders().getFirst("Authorization") + " "
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(responseStatus, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void sendsMemberIdWithAdminKey() {
        client("test-admin-key").unlink("12345");

        assertThat(requests).containsExactly("POST KakaoAK test-admin-key target_id_type=user_id&target_id=12345");
    }

    @Test
    void treatsNotRegisteredMemberAsDone() {
        responseStatus = 400;
        responseBody = "{\"msg\":\"NotRegisteredUserException\",\"code\":-101}";

        assertThatCode(() -> client("test-admin-key").unlink("12345")).doesNotThrowAnyException();
    }

    @Test
    void throwsWithoutSecretsWhenRejected() {
        responseStatus = 401;
        responseBody = "{\"msg\":\"wrong appKey\",\"code\":-401}";

        assertThatThrownBy(() -> client("test-admin-key").unlink("12345"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("kakao unlink rejected");
    }

    @Test
    void reportsMissingAdminKeyAndRejectsInvalidMemberId() {
        assertThat(client("").isKakaoUnlinkConfigured()).isFalse();
        assertThatThrownBy(() -> client("test-admin-key").unlink("1&x=2")).isInstanceOf(IllegalArgumentException.class);
        assertThat(requests).isEmpty();
    }

    private KakaoUnlinkClient client(String adminKey) {
        String unlinkUri = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/user/unlink";
        return new KakaoUnlinkClient(new KakaoAuthProperties("app-key", "https://example.invalid/jwks", 60, adminKey, unlinkUri),
                new ObjectMapper());
    }
}
