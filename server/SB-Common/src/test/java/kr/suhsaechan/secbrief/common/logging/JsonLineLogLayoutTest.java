package kr.suhsaechan.secbrief.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import kr.suhsaechan.secbrief.common.json.JsonSupport;
import org.junit.jupiter.api.Test;

/**
 * 파일 로그 JSON 한 줄: 필드(ts·level·logger·requestId·instance·message·errorType·exception), 민감값 가림, 한 줄 유지
 */
class JsonLineLogLayoutTest {

    @Test
    void writesOneMaskedJsonLineWithRequestIdAndException() throws Exception {
        LoggerContext loggerContext = new LoggerContext();
        JsonLineLogLayout layout = new JsonLineLogLayout();
        layout.setContext(loggerContext);
        layout.setInstance("blue");
        layout.start();
        LoggingEvent event = new LoggingEvent("test", loggerContext.getLogger("kr.test.Sample"), Level.ERROR,
                "[test] failed : token=abc123secret, mail=bob@example.com",
                new IllegalStateException("bad Bearer abcdefghijklmnop"), null);
        event.setMDCPropertyMap(Map.of(LogMdcKeys.REQUEST_ID, "req-1"));

        String line = layout.doLayout(event);

        assertThat(line).endsWith(System.lineSeparator());
        assertThat(line.strip()).doesNotContain("\n");
        JsonNode lineNode = JsonSupport.OBJECT_MAPPER.readTree(line);
        assertThat(lineNode.path("level").asText()).isEqualTo("ERROR");
        assertThat(lineNode.path("logger").asText()).isEqualTo("kr.test.Sample");
        assertThat(lineNode.path("requestId").asText()).isEqualTo("req-1");
        assertThat(lineNode.path("instance").asText()).isEqualTo("blue");
        assertThat(lineNode.path("ts").asText()).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}\\+09:00");
        assertThat(lineNode.path("message").asText()).isEqualTo("[test] failed : token=***, mail=b***@example.com");
        assertThat(lineNode.path("errorType").asText()).isEqualTo("java.lang.IllegalStateException");
        assertThat(lineNode.path("exception").asText()).contains("Bearer ***").doesNotContain("abcdefghijklmnop");
    }
}
