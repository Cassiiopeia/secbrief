package kr.suhsaechan.secbrief.web.health;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.health.HealthCheckRunner;
import kr.suhsaechan.secbrief.application.health.source.SourceCollectFailingMonitor;
import kr.suhsaechan.secbrief.application.health.source.SourceStalledMonitor;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertChannel;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertDeliveryResult;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertMessage;
import kr.suhsaechan.secbrief.common.review.ReviewActionInput;
import kr.suhsaechan.secbrief.common.review.ReviewItem;
import kr.suhsaechan.secbrief.common.review.ReviewItemRepository;
import kr.suhsaechan.secbrief.common.review.ReviewItemStatus;
import kr.suhsaechan.secbrief.common.review.ReviewQueueService;
import kr.suhsaechan.secbrief.application.health.HealthReviewKindHandler;
import kr.suhsaechan.secbrief.operation.health.HealthIncident;
import kr.suhsaechan.secbrief.operation.health.HealthIncidentRepository;
import kr.suhsaechan.secbrief.operation.health.HealthCheckRuleRepository;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import kr.suhsaechan.secbrief.web.support.AdminTestAccounts;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 출처 이상 감지 흐름 (DB, #167): 평소 1시간 1건 출처가 18시간 조용 + 403 연속 실패 > 감지 2건 + 검토 큐 대상 2개 > 운영자 알림 1통(묶음)
 * > 쿨다운 안 재알림 없음 > 확인(검토 큐 처리) > 회복(정상 20분, 대기 대상은 시스템 처리) > 회복 알림 1통, 무시 1일, 출처별 기준 조정, 관리자 화면
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(SourceHealthMonitoringFlowTest.HealthFlowTestConfig.class)
class SourceHealthMonitoringFlowTest extends PostgresContainerTestSupport {

    private static final String SOURCE_CODE = "DAILYSECU";
    private static final String ADMIN_USERNAME = AdminTestAccounts.randomUsername();
    // 판정 시작 시각 (2030-06-02 15:00 서울): 다른 테스트가 지금 시각으로 남긴 같은 출처 기사보다 뒤 (마지막 활동·기준선에 섞이지 않게)
    private static final Instant START = Instant.parse("2030-06-02T06:00:00Z");
    private static final AtomicReference<Instant> NOW = new AtomicReference<>(START);
    private static final List<OperatorAlertMessage> SENT_MESSAGES = new CopyOnWriteArrayList<>();
    private static final String TEST_URL_PREFIX = "https://example.test/health-flow/";

    @Autowired
    private HealthCheckRunner healthCheckRunner;
    @Autowired
    private ReviewQueueService reviewQueueService;
    @Autowired
    private ReviewItemRepository reviewItemRepository;
    @Autowired
    private HealthIncidentRepository healthIncidentRepository;
    @Autowired
    private HealthCheckRuleRepository healthCheckRuleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private MockMvc mockMvc;

    private Source source;

    @BeforeEach
    void seedQuietFailingSource() {
        clearHealthRows();
        NOW.set(START);
        SENT_MESSAGES.clear();
        source = sourceRepository.findByCode(SOURCE_CODE).orElseThrow();
        // 60일 동안 1시간 1건, 18시간 전에 멈춤
        jdbcTemplate.update("""
                insert into article (source_id, kind, region, title, original_url, publisher_name, published_at, collected_at)
                select ?, ?, ?, 'health flow ' || hour_index, ? || hour_index, 'test',
                       ?::timestamptz + hour_index * interval '1 hour', ?::timestamptz + hour_index * interval '1 hour'
                from generate_series(0, ?) hour_index
                """, source.getId(), source.getKind().name(), source.getRegion().name(), TEST_URL_PREFIX,
                Timestamp.from(START.minus(Duration.ofDays(60))), Timestamp.from(START.minus(Duration.ofDays(60))),
                60 * 24 - 18);
        // 최근 수집 3회 403 실패 (그 전은 성공)
        insertRun(START.minus(Duration.ofHours(19)), "SUCCESS", 1, null, 200);
        for (int runIndex = 3; runIndex >= 1; runIndex--) {
            insertRun(START.minus(Duration.ofMinutes(30L * runIndex)), "FAILED", 0, "EXTERNAL_API_ERROR", 403);
        }
    }

    @AfterEach
    void clearSeededRows() {
        clearHealthRows();
    }

    @Test
    void detectsNotifiesAcknowledgesAndRecovers() {
        healthCheckRunner.runChecks();

        HealthIncident stalled = findActiveIncident(SourceStalledMonitor.MONITOR_CODE);
        HealthIncident failing = findActiveIncident(SourceCollectFailingMonitor.MONITOR_CODE);
        // 출처 멈춤은 참고(조용함): 확인할 일(검토 큐) 없이 화면에만 (#316)
        assertThat(stalled.getReviewItemId()).isNull();
        assertThat(stalled.getSeverity()).isEqualTo(HealthSeverity.NOTICE);
        // 운영자가 처리할 대상은 공통 검토 큐에 (근거 = 이상 판정 1회)
        ReviewItem failingReviewItem = reviewItemRepository.findById(failing.getReviewItemId()).orElseThrow();
        assertThat(failingReviewItem.getKindCode()).isEqualTo(HealthReviewKindHandler.KIND_CODE);
        assertThat(failingReviewItem.getStatus()).isEqualTo(ReviewItemStatus.PENDING);
        assertThat(failingReviewItem.getDisplayName()).isEqualTo("데일리시큐 · 수집 실패 반복");
        assertThat(stalled.getSummary()).contains("18시간째");
        assertThat(failing.getSummary()).contains("3회 연속").contains("응답 403");
        // 한 판정의 감지는 한 통으로
        assertThat(SENT_MESSAGES).hasSize(1);
        assertThat(SENT_MESSAGES.get(0).title()).startsWith("운영 이상");
        // 출처 멈춤은 화면 표시만 (#293)
        assertThat(SENT_MESSAGES.get(0).body()).contains("데일리시큐 · 수집 실패 반복").doesNotContain("출처 멈춤");

        // 쿨다운 안: 다시 보내지 않음
        NOW.set(START.plus(Duration.ofMinutes(10)));
        healthCheckRunner.runChecks();
        assertThat(SENT_MESSAGES).hasSize(1);

        // 확인 (검토 큐 처리): 알림 멈춤, 감지 기록은 진행 중
        reviewQueueService.process(failing.getReviewItemId(), HealthReviewKindHandler.ACKNOWLEDGE_ACTION,
                ReviewActionInput.empty(), ADMIN_USERNAME);
        assertThat(reviewItemRepository.findById(failing.getReviewItemId()).orElseThrow().getResolutionAction())
                .isEqualTo(HealthReviewKindHandler.ACKNOWLEDGE_ACTION);
        assertThat(healthIncidentRepository.findById(stalled.getId()).orElseThrow().isActive()).isTrue();
        assertThat(healthIncidentRepository.findById(failing.getId()).orElseThrow().isActive()).isTrue();

        // 다시 수집 성공 (새 글 2건)
        Instant recoveredAt = START.plus(Duration.ofMinutes(15));
        insertRun(recoveredAt, "SUCCESS", 2, null, 200);
        jdbcTemplate.update("update article set collected_at = ? where original_url = ?", Timestamp.from(recoveredAt),
                TEST_URL_PREFIX + (60 * 24 - 18));

        // 정상 첫 판정: 20분이 안 지나 아직 회복 전
        NOW.set(START.plus(Duration.ofMinutes(20)));
        healthCheckRunner.runChecks();
        assertThat(healthIncidentRepository.findById(failing.getId()).orElseThrow().isActive()).isTrue();

        // 마지막 이상(10분) + 20분 > 회복, 회복 알림 1통 (알렸던 수집 실패만)
        NOW.set(START.plus(Duration.ofMinutes(30)));
        healthCheckRunner.runChecks();
        assertThat(healthIncidentRepository.findById(stalled.getId()).orElseThrow().isActive()).isFalse();
        assertThat(healthIncidentRepository.findById(failing.getId()).orElseThrow().isActive()).isFalse();
        // 이미 확인한 대상은 회복해도 확인 기록 그대로 (대기 중인 대상의 자동 회복은 아래 무시 시험이 확인)
        assertThat(reviewItemRepository.findById(failing.getReviewItemId()).orElseThrow().getResolutionAction())
                .isEqualTo(HealthReviewKindHandler.ACKNOWLEDGE_ACTION);
        assertThat(SENT_MESSAGES).hasSize(2);
        assertThat(SENT_MESSAGES.get(1).title()).isEqualTo("운영 회복 1건");
        assertThat(SENT_MESSAGES.get(1).body()).doesNotContain("출처 멈춤");

        // 이미 회복 알림을 보냄: 더 보내지 않음
        NOW.set(START.plus(Duration.ofMinutes(40)));
        healthCheckRunner.runChecks();
        assertThat(SENT_MESSAGES).hasSize(2);
    }

    @Test
    void disabledMonitorForSourceDoesNotDetect() throws Exception {
        mockMvc.perform(post("/admin/sources/{sourceCode}/health/rules/{monitorCode}", SOURCE_CODE,
                        SourceStalledMonitor.MONITOR_CODE).param("threshold", "").with(csrf())
                        .with(user(ADMIN_USERNAME).roles("ADMIN")))
                .andExpect(status().is3xxRedirection());
        // 범위 밖 기준값은 거부 (기본값 설정 규칙 1~100)
        mockMvc.perform(post("/admin/sources/{sourceCode}/health/rules/{monitorCode}", SOURCE_CODE,
                        SourceCollectFailingMonitor.MONITOR_CODE).param("enabled", "true").param("threshold", "1")
                        .with(csrf()).with(user(ADMIN_USERNAME).roles("ADMIN")))
                .andExpect(status().is3xxRedirection());

        healthCheckRunner.runChecks();

        assertThat(healthCheckRuleRepository.findByMonitorCodeAndTargetKey(SourceStalledMonitor.MONITOR_CODE, SOURCE_CODE))
                .hasValueSatisfying(rule -> assertThat(rule.isEnabled()).isFalse());
        assertThat(healthCheckRuleRepository.findByMonitorCodeAndTargetKey(SourceCollectFailingMonitor.MONITOR_CODE, SOURCE_CODE))
                .isEmpty();
        assertThat(findActiveIncidents(SourceStalledMonitor.MONITOR_CODE)).isEmpty();
        assertThat(findActiveIncidents(SourceCollectFailingMonitor.MONITOR_CODE)).hasSize(1);
    }

    @Test
    void ignoredIncidentReturnsToPendingAfterOneDayWhenStillAbnormal() {
        healthCheckRunner.runChecks();
        HealthIncident failing = findActiveIncident(SourceCollectFailingMonitor.MONITOR_CODE);

        reviewQueueService.process(failing.getReviewItemId(), "ignore", ReviewActionInput.empty(), ADMIN_USERNAME);
        NOW.set(START.plus(Duration.ofHours(7)));
        healthCheckRunner.runChecks();
        assertThat(reviewItemRepository.findById(failing.getReviewItemId()).orElseThrow().getStatus())
                .isEqualTo(ReviewItemStatus.IGNORED);
        // 무시한 대상은 쿨다운이 지나도 알리지 않음 (같이 감지된 멈춤은 화면 표시만)
        assertThat(SENT_MESSAGES).hasSize(1);

        // 무시 1일이 지났는데 아직 이상: 다음 판정의 근거로 다시 대기 > 알림
        NOW.set(START.plus(Duration.ofDays(1)).plus(Duration.ofMinutes(10)));
        healthCheckRunner.runChecks();
        assertThat(reviewItemRepository.findById(failing.getReviewItemId()).orElseThrow().getStatus())
                .isEqualTo(ReviewItemStatus.PENDING);
        assertThat(SENT_MESSAGES.get(SENT_MESSAGES.size() - 1).body()).contains("수집 실패 반복");
    }

    @Test
    void adminPagesShowDetectedAlerts() throws Exception {
        healthCheckRunner.runChecks();

        getAsAdmin("/admin/health").andExpect(status().isOk())
                .andExpect(content().string(containsString("데일리시큐")))
                .andExpect(content().string(containsString("조용한 출처")))
                .andExpect(content().string(containsString("수집이 3회 연속 실패했어요")))
                .andExpect(content().string(containsString("화면 표시만")))
                .andExpect(content().string(containsString("이 브라우저로 받기")))
                .andExpect(content().string(containsString("/admin/reviews/OPERATION_HEALTH")));
        // 확인·무시는 공통 검토 큐 화면
        getAsAdmin("/admin/reviews/OPERATION_HEALTH").andExpect(status().isOk())
                .andExpect(content().string(containsString("데일리시큐 · 수집 실패 반복")))
                .andExpect(content().string(containsString("/actions/acknowledge")));
        getAsAdmin("/admin/sources/" + SOURCE_CODE + "/health").andExpect(status().isOk())
                .andExpect(content().string(containsString("최근 14일")))
                .andExpect(content().string(containsString("data-source-health-day")))
                .andExpect(content().string(containsString("수집이 3회 연속 실패했어요")));
        getAsAdmin("/admin").andExpect(status().isOk())
                .andExpect(content().string(containsString("검토할 일이")));
        getAsAdmin("/admin/sources").andExpect(status().isOk())
                .andExpect(content().string(containsString("출처 멈춤 · 조용함(참고)")));
        // 서비스 워커: /admin/ 전체를 맡도록 허용 헤더, 로그인 없이
        mockMvc.perform(get("/admin/js/operator-alert-worker.js")).andExpect(status().isOk())
                .andExpect(header().string("Service-Worker-Allowed", "/admin/"));
    }

    private HealthIncident findActiveIncident(String monitorCode) {
        List<HealthIncident> incidents = findActiveIncidents(monitorCode);
        assertThat(incidents).hasSize(1);
        return incidents.get(0);
    }

    private List<HealthIncident> findActiveIncidents(String monitorCode) {
        return healthIncidentRepository.findAll().stream()
                .filter(incident -> incident.getMonitorCode().equals(monitorCode) && incident.getTargetKey().equals(SOURCE_CODE))
                .filter(HealthIncident::isActive)
                .toList();
    }

    private void insertRun(Instant startedAt, String status, int newCount, String errorCode, Integer httpStatus) {
        jdbcTemplate.update("""
                insert into collect_run (source_id, started_at, finished_at, status, new_count, error_code, fetched_count,
                                         rejected_count, duplicate_count, merged_count, http_status)
                values (?, ?, ?, ?, ?, ?, ?, ?, 0, 0, ?)
                """, source.getId(), Timestamp.from(startedAt), Timestamp.from(startedAt.plusSeconds(5)), status, newCount,
                errorCode, errorCode == null ? newCount : null, errorCode == null ? 0 : null, httpStatus);
    }

    private void clearHealthRows() {
        jdbcTemplate.update("delete from health_incident");
        jdbcTemplate.update("delete from review_item where kind_code = ?", HealthReviewKindHandler.KIND_CODE);
        // 마이그레이션 시드 규칙(updated_by system, 논문 출처 멈춤·폭증 끔 #193)은 남김: 다른 테스트가 시드를 확인
        jdbcTemplate.update("delete from health_check_rule where updated_by <> 'system'");
        jdbcTemplate.update("delete from operator_alert_dispatch");
        jdbcTemplate.update("delete from collect_run");
        jdbcTemplate.update("delete from article where original_url like ?", TEST_URL_PREFIX + "%");
    }

    private org.springframework.test.web.servlet.ResultActions getAsAdmin(String path) throws Exception {
        return mockMvc.perform(get(path).with(user(ADMIN_USERNAME).roles("ADMIN")));
    }

    @TestConfiguration
    static class HealthFlowTestConfig {

        // 테스트마다 옮기는 시계
        @Bean
        @Primary
        Clock testClock() {
            return new Clock() {
                @Override
                public ZoneId getZone() {
                    return ZoneOffset.UTC;
                }

                @Override
                public Clock withZone(ZoneId zone) {
                    return this;
                }

                @Override
                public Instant instant() {
                    return NOW.get();
                }
            };
        }

        // 보낸 알림을 모으는 채널 (받는 기기 1대)
        @Bean
        OperatorAlertChannel recordingOperatorAlertChannel() {
            return new OperatorAlertChannel() {
                @Override
                public String channelCode() {
                    return "TEST_RECORDING";
                }

                @Override
                public OperatorAlertDeliveryResult deliver(OperatorAlertMessage message) {
                    SENT_MESSAGES.add(message);
                    return new OperatorAlertDeliveryResult(1, 1, 0);
                }
            };
        }
    }
}
