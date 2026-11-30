package kr.suhsaechan.secbrief.web.paper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperRepository;
import kr.suhsaechan.secbrief.advisory.paper.PaperSaveService;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummary;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.notification.inbox.NotificationDetailResponse;
import kr.suhsaechan.secbrief.application.notification.inbox.NotificationQueryService;
import kr.suhsaechan.secbrief.application.paper.PaperDigestService;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.push.PushMessage;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 논문 묶음 알림 흐름 (DB, 발송기는 가짜): 설정 API(모르는 분야 빠짐, 끄면 기기 삭제), 받을 요일·시각이 된 기기에 구독 분야만 1통,
 * 같은 주 두 번 안 보냄, 기기 전용 PAPER_DIGEST 기록 상세에 논문 카드, 푸시 data 는 논문 탭
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaperDigestFlowTest extends PostgresContainerTestSupport {

    private static final String PUSH_TOKEN = "ExponentPushToken[paper-digest-test]";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PaperSaveService paperSaveService;
    @Autowired
    private PaperRepository paperRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private TransactionTemplate transactionTemplate;
    @Autowired
    private PaperDigestService paperDigestService;
    @Autowired
    private NotificationRepository notificationRepository;
    @Autowired
    private NotificationQueryService notificationQueryService;
    @Autowired
    private PushDeviceRepository pushDeviceRepository;
    @MockitoBean
    private PushSender pushSender;

    private PaperTestPapers paperTestPapers;

    @BeforeEach
    void savePapersAndDevice() {
        paperTestPapers = new PaperTestPapers(paperSaveService, paperRepository, sourceRepository, jdbcTemplate);
        paperTestPapers.clear();
        jdbcTemplate.update("delete from push_device");
        Instant collectedAt = Instant.now();
        paperTestPapers.save("ARXIV_CS_CR", PaperTestPapers.arxivPaper("2611.20001", "Invented Agent Sandbox",
                collectedAt.minusSeconds(60)), collectedAt);
        paperTestPapers.save("IACR_EPRINT", PaperTestPapers.arxivPaper("2026/9101", "Invented Hash Collision Toy",
                collectedAt.minusSeconds(120)), collectedAt);
        markSummarized("https://arxiv.org/abs/2611.20001", "AI_SECURITY");
        markSummarized("https://arxiv.org/abs/2026/9101", "CRYPTOGRAPHY");
        given(pushSender.isAvailable()).willReturn(true);
        given(pushSender.send(anyList())).willAnswer(invocation -> {
            List<PushMessage> messages = invocation.getArgument(0);
            return messages.stream().map(message -> PushSendOutcome.accepted(message.pushToken(), "ticket-" + message.pushToken()))
                    .toList();
        });
    }

    @Test
    void sendsWeeklyDigestOnlyWithSubscribedTopicsOncePerWeek() throws Exception {
        String today = Instant.now().atZone(SEOUL).getDayOfWeek().name();
        mockMvc.perform(put("/api/v1/push-devices/paper-digest").contentType(MediaType.APPLICATION_JSON).content("""
                        {"pushToken":"%s","platform":"ANDROID","cadence":"WEEKLY","topicCodes":["AI_SECURITY","NOT_A_TOPIC"],
                         "dayOfWeek":"%s","deliveryTime":"00:00","timeZone":"Asia/Seoul"}
                        """.formatted(PUSH_TOKEN, today)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cadence").value("WEEKLY"))
                .andExpect(jsonPath("$.data.topicCodes[0]").value("AI_SECURITY"))
                .andExpect(jsonPath("$.data.topicCodes.length()").value(1))
                .andExpect(jsonPath("$.data.deliveryTime").value("00:00"))
                .andExpect(jsonPath("$.data.isDeviceRegistered").value(true));

        int acceptedCount = paperDigestService.sendDueDigests();
        int secondAcceptedCount = paperDigestService.sendDueDigests();

        ArgumentCaptor<List<PushMessage>> messagesCaptor = ArgumentCaptor.captor();
        verify(pushSender).send(messagesCaptor.capture());
        PushMessage pushMessage = messagesCaptor.getValue().get(0);
        Notification notification = notificationRepository.findAll().stream()
                .filter(storedNotification -> storedNotification.getKind() == NotificationKind.PAPER_DIGEST)
                .findFirst().orElseThrow();
        NotificationDetailResponse detail = notificationQueryService.findNotification(notification.getId());
        assertThat(acceptedCount).isEqualTo(1);
        assertThat(secondAcceptedCount).isZero();
        assertThat(pushMessage.title()).isEqualTo("이번 주 새 보안 논문 1편");
        assertThat(pushMessage.data()).containsEntry("notificationKind", "PAPER_DIGEST").containsEntry("targetTab", "papers");
        assertThat(notification.getPushDeviceId()).isNotNull();
        assertThat(notification.getPushedAt()).isNotNull();
        assertThat(detail.paperDigest().paperCount()).isEqualTo(1);
        assertThat(detail.paperDigest().papers().get(0).landingUrl()).isEqualTo("https://arxiv.org/abs/2611.20001");
    }

    @Test
    void doesNotSendBeforeDeliveryDayAndDeletesDeviceWhenTurnedOffWithoutOtherAlerts() throws Exception {
        // 주의 마지막 시각 (일요일 23:59): 그 1분 안에 돌리지 않는 한 아직 받을 때가 아님
        mockMvc.perform(put("/api/v1/push-devices/paper-digest").contentType(MediaType.APPLICATION_JSON).content("""
                        {"pushToken":"%s","platform":"IOS","cadence":"WEEKLY","topicCodes":[],"dayOfWeek":"SUNDAY","deliveryTime":"23:59"}
                        """.formatted(PUSH_TOKEN)))
                .andExpect(status().isOk());

        int acceptedCount = paperDigestService.sendDueDigests();

        assertThat(acceptedCount).isZero();
        verify(pushSender, never()).send(anyList());

        mockMvc.perform(put("/api/v1/push-devices/paper-digest").contentType(MediaType.APPLICATION_JSON).content("""
                        {"pushToken":"%s","platform":"IOS","cadence":"OFF"}
                        """.formatted(PUSH_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cadence").value("OFF"))
                .andExpect(jsonPath("$.data.isDeviceRegistered").value(false));
        assertThat(pushDeviceRepository.findByPushToken(PUSH_TOKEN)).isEmpty();
    }

    @Test
    void rejectsUnknownCadenceAndBadTimeZone() throws Exception {
        mockMvc.perform(put("/api/v1/push-devices/paper-digest").contentType(MediaType.APPLICATION_JSON).content("""
                        {"pushToken":"%s","platform":"IOS","cadence":"WEEKLY","timeZone":"Mars/Base"}
                        """.formatted(PUSH_TOKEN)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_TIME_ZONE"));
        mockMvc.perform(put("/api/v1/push-devices/paper-digest").contentType(MediaType.APPLICATION_JSON).content("""
                        {"pushToken":"%s","platform":"IOS","cadence":"HOURLY"}
                        """.formatted(PUSH_TOKEN)))
                .andExpect(status().isBadRequest());
    }

    private void markSummarized(String landingUrl, String topicCode) {
        Paper paper = paperTestPapers.findByLandingUrl(landingUrl);
        transactionTemplate.executeWithoutResult(status -> paperRepository.findById(paper.getId()).orElseThrow()
                .recordSummarySuccess("가상 논문 " + topicCode, new PaperSummary("가상 한 줄", "가상 문제", "가상 방법", "가상 결과",
                        List.of()), topicCode, Instant.now()));
    }
}
