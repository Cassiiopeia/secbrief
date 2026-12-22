package kr.suhsaechan.secbrief.application.operatoralert;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.ai.calllog.AiCallLogRepository;
import kr.suhsaechan.secbrief.advisory.ai.calllog.AiCallSummary;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.application.ai.AiBudgetGuard;
import kr.suhsaechan.secbrief.application.ai.AiMonthlyBudgetStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 관제소 AI 비용 전송 (#364): 호출 기록 합계 > 확인할 일 5개(오늘 비용, 이번 달 비용, 호출, 실패율, 급증) > POST /attention
 * 장애·한도·실패 급증 알림은 기존 감시(HealthMonitor)가 담당, 토큰이 비면 보내지 않음
 */
@Slf4j
@Service
public class ControlTowerAiCostPushService {

    private static final String TOKEN_HEADER = "X-Control-Token";
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);
    private static final int SPIKE_BASE_DAYS = 7;
    // 급증 기준: 최근 7일 평균의 3배, 최소 1 USD
    private static final BigDecimal SPIKE_MULTIPLE = BigDecimal.valueOf(3);
    private static final BigDecimal SPIKE_FLOOR_USD = BigDecimal.ONE;

    private final ControlTowerProperties properties;
    private final AiCallLogRepository aiCallLogRepository;
    private final AiBudgetGuard aiBudgetGuard;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    // 리다이렉트를 따라가지 않음 (토큰 유출 방지)
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(REQUEST_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER).build();

    public ControlTowerAiCostPushService(ControlTowerProperties properties, AiCallLogRepository aiCallLogRepository,
                                         AiBudgetGuard aiBudgetGuard, ObjectMapper objectMapper, Clock clock) {
        this.properties = properties;
        this.aiCallLogRepository = aiCallLogRepository;
        this.aiBudgetGuard = aiBudgetGuard;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public void push() {
        if (!properties.isConfigured()) {
            return;
        }
        try {
            send(objectMapper.writeValueAsString(buildSnapshot()));
        } catch (JsonProcessingException | RuntimeException exception) {
            log.warn("[control tower] ai cost snapshot failed : cause={}", exception.getClass().getSimpleName());
        }
    }

    private Map<String, Object> buildSnapshot() {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("schema", "attention");
        snapshot.put("version", "1.0");
        snapshot.put("source", Map.of("app", properties.project(), "environment", "production"));
        snapshot.put("generated_at", clock.instant().truncatedTo(ChronoUnit.MILLIS).toString());
        snapshot.put("items", buildItems());
        return snapshot;
    }

    private List<Map<String, Object>> buildItems() {
        Instant startOfToday = SeoulCalendar.startOfToday(clock.instant());
        AiCallSummary today = aiCallLogRepository.summarizeSince(startOfToday);
        BigDecimal todayCost = costOf(today);
        BigDecimal previousCost = costOf(aiCallLogRepository.summarizeSince(
                startOfToday.minus(SPIKE_BASE_DAYS, ChronoUnit.DAYS))).subtract(todayCost);
        BigDecimal spikeLimit = previousCost.doubleValue() <= 0 ? SPIKE_FLOOR_USD
                : BigDecimal.valueOf(previousCost.doubleValue() / SPIKE_BASE_DAYS)
                        .multiply(SPIKE_MULTIPLE).max(SPIKE_FLOOR_USD);
        double failureRate = today.totalCallCount() == 0
                ? 0 : today.totalFailureCount() * 100.0 / today.totalCallCount();

        List<Map<String, Object>> items = new ArrayList<>();
        items.add(toGauge("ai.cost_today", "AI 오늘 비용", todayCost, null, "USD"));
        AiMonthlyBudgetStatus month = aiBudgetGuard.findMonthlyBudgetStatus();
        if (month.usedCostUsd() != null) {
            BigDecimal budget = month.budgetUsd();
            items.add(toGauge("ai.cost_month", "AI 이번 달 비용", month.usedCostUsd(),
                    budget.signum() > 0 ? budget : null, "USD"));
        }
        items.add(toGauge("ai.calls_today", "AI 오늘 호출", today.totalCallCount(), null, "회"));
        items.add(toGauge("ai.failure_rate", "AI 오늘 실패율", failureRate, null, "%"));
        items.add(toGauge("ai.cost_spike", "AI 비용 급증", todayCost, spikeLimit, "USD"));
        return items;
    }

    private static BigDecimal costOf(AiCallSummary summary) {
        return summary.estimatedCostUsd() == null ? BigDecimal.ZERO : summary.estimatedCostUsd();
    }

    // limit 이 있고 값이 넘으면 warning
    private static Map<String, Object> toGauge(String key, String label, Number value, BigDecimal limit, String unit) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("key", key);
        item.put("label", label);
        item.put("kind", "gauge");
        item.put("level", limit != null && value.doubleValue() > limit.doubleValue() ? "warning" : "ok");
        item.put("value", value);
        if (limit != null) {
            item.put("limit", limit);
        }
        item.put("unit", unit);
        return item;
    }

    // 확인할 일 입구: 이벤트 입구 주소의 /events > /attention/{project}/api
    private void send(String json) {
        String url = properties.eventsUrl().replaceFirst("/events$", "/attention/" + properties.project() + "/api");
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Content-Type", "application/json")
                    .header(TOKEN_HEADER, properties.token())
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();
            int status = httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status / 100 != 2) {
                log.warn("[control tower] attention rejected : status={}", status);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (IOException | IllegalArgumentException exception) {
            log.warn("[control tower] attention failed : cause={}", exception.getClass().getSimpleName());
        }
    }
}
