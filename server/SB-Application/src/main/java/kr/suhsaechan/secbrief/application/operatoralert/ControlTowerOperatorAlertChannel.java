package kr.suhsaechan.secbrief.application.operatoralert;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import kr.suhsaechan.secbrief.common.text.TextTruncation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 관제소 알림 허브 채널 (#267): POST /control/events (X-Control-Token) > 관제소가 디스코드로 전달
 * 규격: suh-project-control docs/control-tower/events/README.md (제목 200자, 본문 2000자, 202 접수)
 */
@Slf4j
@Component
public class ControlTowerOperatorAlertChannel implements OperatorAlertChannel {

    private static final String CHANNEL_CODE = "CONTROL_TOWER";
    // 알림 종류: 회복도 같은 채널에서 이어 읽게 하나만 씀
    private static final String EVENT_KIND = "error";
    private static final String TOKEN_HEADER = "X-Control-Token";
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);
    private static final int ACCEPTED_STATUS = 202;
    private static final int MAXIMUM_TITLE_LENGTH = 200;
    private static final int MAXIMUM_BODY_LENGTH = 2000;
    private static final String TITLE_PREFIX = "[secbrief] ";

    private final ControlTowerProperties properties;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    // 리다이렉트를 따라가지 않음 (토큰 유출 방지)
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(REQUEST_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER).build();

    public ControlTowerOperatorAlertChannel(ControlTowerProperties properties, ObjectMapper objectMapper, Clock clock) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Override
    public String channelCode() {
        return CHANNEL_CODE;
    }

    // 관제소는 해결 처리에 회복이 필요함
    @Override
    public boolean isQuietRecoveryTarget() {
        return true;
    }

    public boolean isConfigured() {
        return properties.isConfigured();
    }

    @Override
    public OperatorAlertDeliveryResult deliver(OperatorAlertMessage message) {
        if (!properties.isConfigured()) {
            return OperatorAlertDeliveryResult.NO_RECIPIENT;
        }
        boolean isAccepted = send(message);
        return new OperatorAlertDeliveryResult(1, isAccepted ? 1 : 0, isAccepted ? 0 : 1);
    }

    private boolean send(OperatorAlertMessage message) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(properties.eventsUrl()))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Content-Type", "application/json")
                    .header(TOKEN_HEADER, properties.token())
                    .POST(HttpRequest.BodyPublishers.ofString(toEventJson(message), StandardCharsets.UTF_8))
                    .build();
            int status = httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status != ACCEPTED_STATUS) {
                log.warn("[operator alert] control tower rejected {} : project={}", status, properties.project());
            }
            return status == ACCEPTED_STATUS;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return false;
        } catch (IOException | IllegalArgumentException exception) {
            log.warn("[operator alert] control tower failed : cause={}", exception.getClass().getSimpleName());
            return false;
        }
    }

    String toEventJson(OperatorAlertMessage message) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("project", properties.project());
        event.put("kind", EVENT_KIND);
        event.put("severity", message.level().name().toLowerCase());
        event.put("title", TextTruncation.truncateKeepingSurrogatePairs(TITLE_PREFIX + message.title(), MAXIMUM_TITLE_LENGTH));
        event.put("body", TextTruncation.truncateKeepingSurrogatePairs(message.body(), MAXIMUM_BODY_LENGTH));
        if (properties.adminBaseUrl() != null && properties.adminBaseUrl().startsWith("https://")) {
            event.put("url", properties.adminBaseUrl() + message.openPath());
        }
        event.put("dedupe_key", toDedupeKey(message));
        if (message.openCount() != null) {
            event.put("open_count", message.openCount());
        }
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("control tower event serialization failed", exception);
        }
    }

    // 같은 내용은 같은 키 (두 서버가 함께 보내도 1번), 시험 알림은 매번 새 키
    private String toDedupeKey(OperatorAlertMessage message) {
        String content = message.title() + "\n" + message.body();
        return message.alertCount() == 0
                ? "operator-alert-test-" + clock.instant().toEpochMilli()
                : "operator-alert-" + UUID.nameUUIDFromBytes(content.getBytes(StandardCharsets.UTF_8));
    }
}
