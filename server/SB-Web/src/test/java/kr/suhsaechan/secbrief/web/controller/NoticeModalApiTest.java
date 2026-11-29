package kr.suhsaechan.secbrief.web.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageStorage;
import kr.suhsaechan.secbrief.member.constant.NoticeTargetPlatform;
import kr.suhsaechan.secbrief.member.entity.NoticeDisplay;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.member.repository.NoticeDisplayRepository;
import kr.suhsaechan.secbrief.member.repository.NoticeImageOrphanRepository;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import kr.suhsaechan.secbrief.web.support.ImageStorageStub;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 공지 모달 공개 API (DB, #130): 노출 기간·대상 플랫폼·우선순위 순, 예약 공지 숨김(알림함 목록·최근 번호·상세), 응답 모양 계약, 이미지 캐시, 모달 집계
 * 관리자 공지 테스트와 같은 가짜 빈 (컨텍스트 1개 공유)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NoticeModalApiTest extends PostgresContainerTestSupport {

    private static final String MODAL_PATH = "/api/v1/notices/modal";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private NotificationRepository notificationRepository;
    @Autowired
    private NoticeDisplayRepository noticeDisplayRepository;
    @Autowired
    private NoticeImageOrphanRepository noticeImageOrphanRepository;
    @MockitoBean
    private PushSender pushSender;
    @MockitoBean
    private ArticleImageStorage imageStorage;

    private ImageStorageStub imageStorageStub;
    private final Instant now = Instant.now();

    @BeforeEach
    void clearNotices() {
        noticeImageOrphanRepository.deleteAll();
        noticeDisplayRepository.deleteAll();
        notificationRepository.deleteAll();
        imageStorageStub = ImageStorageStub.install(imageStorage);
    }

    @Test
    void returnsShowingNoticesForPlatformByPriority() throws Exception {
        long lowAll = saveModalNotice("전체 낮음", 10, NoticeTargetPlatform.ALL, null, null);
        long highIos = saveModalNotice("iOS 높음", 90, NoticeTargetPlatform.IOS, null, null);
        long android = saveModalNotice("Android", 50, NoticeTargetPlatform.ANDROID, null, null);
        saveModalNotice("예약", 100, NoticeTargetPlatform.ALL, now.plus(1, ChronoUnit.DAYS), null);
        saveModalNotice("끝남", 100, NoticeTargetPlatform.ALL, null, now.minusSeconds(1));
        notificationRepository.save(Notification.createNotice("모달 꺼짐", "본문", null, false, now));

        assertThat(listModalIds("IOS")).containsExactly(highIos, lowAll);
        assertThat(listModalIds("android")).containsExactly(android, lowAll);
        assertThat(listModalIds("WEB")).containsExactly(lowAll);
        assertThat(listModalIds(null)).containsExactly(lowAll);
        mockMvc.perform(get(MODAL_PATH)).andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void matchesContractShapeAndServesCachedImage() throws Exception {
        long noticeId = saveModalNotice("점검 안내", 10, NoticeTargetPlatform.ALL, null, now.plus(7, ChronoUnit.DAYS));
        NoticeDisplay display = noticeDisplayRepository.findById(noticeId).orElseThrow();
        display.changeImage("notices/2026/11/11111111-2222-3333-4444-555555555555.jpg", 1200, 600);
        display.changeImageAltText("점검 시간표");
        display.changeCallToAction("경보 보기", "/alert-level");
        display.increaseContentVersion();
        noticeDisplayRepository.save(display);
        imageStorageStub.storedBytesByObjectKey().put(display.getImageObjectKey(), new byte[]{(byte) 0xFF, (byte) 0xD8});

        JsonNode modalData = getData(MODAL_PATH + "?platform=IOS");
        assertSameShape(modalData, readContract("notice-modal.json"), "$");
        JsonNode modalNotice = modalData.path("notices").get(0);
        assertThat(modalNotice.path("contentVersion").asInt()).isEqualTo(2);
        assertThat(modalNotice.path("image").path("path").asText())
                .isEqualTo("/api/v1/notices/" + noticeId + "/image?v=11111111-2222-3333-4444-555555555555");
        assertThat(modalNotice.path("callToAction").path("kind").asText()).isEqualTo("APP_ROUTE");

        mockMvc.perform(get(modalNotice.path("image").path("path").asText()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("Cache-Control", "public, max-age=31536000, immutable"));
        mockMvc.perform(get("/api/v1/notices/999999/image")).andExpect(status().isNotFound());
    }

    @Test
    void noticeDetailCarriesImageAndWebButtonWithContractShape() throws Exception {
        Notification notice = notificationRepository.save(Notification.createNotice("점검 안내", "본문",
                "https://secbrief.suhsaechan.kr/notice", false, now));
        NoticeDisplay display = NoticeDisplay.defaultsFor(notice.getId());
        display.changeImage("notices/2026/11/a.jpg", 1200, 600);
        noticeDisplayRepository.save(display);

        JsonNode detailData = getData("/api/v1/notifications/" + notice.getId());
        assertSameShape(detailData, readContract("notice-detail.json"), "$");
        assertThat(detailData.path("callToAction").path("label").asText()).isEqualTo("자세히 보기");
        assertThat(detailData.path("callToAction").path("target").asText()).isEqualTo("https://secbrief.suhsaechan.kr/notice");
    }

    @Test
    void countsModalEventsWithoutDeviceIdentifiers() throws Exception {
        long noticeId = saveModalNotice("점검 안내", 10, NoticeTargetPlatform.ALL, null, null);
        for (String modalEvent : List.of("SHOWN", "SHOWN", "CLOSED", "SNOOZED", "CTA_TAPPED")) {
            mockMvc.perform(post("/api/v1/notices/" + noticeId + "/modal-events").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"event\":\"" + modalEvent + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.event").value(modalEvent));
        }
        NoticeDisplay display = noticeDisplayRepository.findById(noticeId).orElseThrow();
        assertThat(display.getModalShownCount()).isEqualTo(2);
        assertThat(display.getModalClosedCount()).isEqualTo(1);
        assertThat(display.getModalSnoozedCount()).isEqualTo(1);
        assertThat(display.getModalCtaTappedCount()).isEqualTo(1);

        mockMvc.perform(post("/api/v1/notices/" + noticeId + "/modal-events").contentType(MediaType.APPLICATION_JSON)
                .content("{\"event\":\"LIKED\"}")).andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/notices/" + noticeId + "/modal-events").contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/notices/999999/modal-events").contentType(MediaType.APPLICATION_JSON)
                .content("{\"event\":\"SHOWN\"}")).andExpect(status().isNotFound());
    }

    @Test
    void hidesScheduledNoticeFromInboxListLatestIdAndDetailUntilStart() throws Exception {
        Notification visibleNotice = notificationRepository.save(Notification.createNotice("지금 공지", "본문", null, false, now));
        Notification scheduledNotice = notificationRepository.save(Notification.createNotice("예약 공지", "본문", null, false, now));
        NoticeDisplay scheduledDisplay = NoticeDisplay.defaultsFor(scheduledNotice.getId());
        // 모달을 켜지 않아도 노출 시작이 기준
        scheduledDisplay.changeModal(false, now.plus(1, ChronoUnit.HOURS), null, 0, NoticeTargetPlatform.ALL);
        noticeDisplayRepository.save(scheduledDisplay);

        assertThat(listInboxNoticeIds()).containsExactly(visibleNotice.getId());
        mockMvc.perform(get("/api/v1/notifications/latest"))
                .andExpect(jsonPath("$.data.latestNoticeId").value(visibleNotice.getId()));
        mockMvc.perform(get("/api/v1/notifications/" + scheduledNotice.getId()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"));

        // 시작 시각이 지나면 (여기서는 시작을 과거로 옮김) 목록·최근 번호·상세 모두 보임
        scheduledDisplay.changeModal(false, now.minusSeconds(1), null, 0, NoticeTargetPlatform.ALL);
        noticeDisplayRepository.save(scheduledDisplay);
        assertThat(listInboxNoticeIds()).containsExactlyInAnyOrder(visibleNotice.getId(), scheduledNotice.getId());
        mockMvc.perform(get("/api/v1/notifications/latest"))
                .andExpect(jsonPath("$.data.latestNoticeId").value(scheduledNotice.getId()));
        mockMvc.perform(get("/api/v1/notifications/" + scheduledNotice.getId())).andExpect(status().isOk());
    }

    private List<Long> listInboxNoticeIds() throws Exception {
        List<Long> ids = new ArrayList<>();
        getData("/api/v1/notifications?kind=NOTICE").path("items").forEach(item -> ids.add(item.path("id").asLong()));
        return ids;
    }

    private long saveModalNotice(String title, int priority, NoticeTargetPlatform targetPlatform, Instant startsAt,
                                 Instant endsAt) {
        Notification notice = notificationRepository.save(Notification.createNotice(title, "본문", null, false, now));
        NoticeDisplay display = NoticeDisplay.defaultsFor(notice.getId());
        display.changeModal(true, startsAt, endsAt, priority, targetPlatform);
        noticeDisplayRepository.save(display);
        return notice.getId();
    }

    private List<Long> listModalIds(String platform) throws Exception {
        List<Long> ids = new ArrayList<>();
        getData(platform == null ? MODAL_PATH : MODAL_PATH + "?platform=" + platform).path("notices")
                .forEach(notice -> ids.add(notice.path("id").asLong()));
        return ids;
    }

    private JsonNode getData(String path) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get(path)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).path("data");
    }

    private JsonNode readContract(String fileName) throws IOException {
        try (InputStream contract = getClass().getResourceAsStream("/contract/" + fileName)) {
            return objectMapper.readTree(contract);
        }
    }

    // 키 모양 비교: 객체는 키 집합이 같아야 함, 배열은 둘 다 비지 않았으면 첫 원소끼리 (값은 비교하지 않음)
    private static void assertSameShape(JsonNode actual, JsonNode contract, String path) {
        if (contract.isObject()) {
            assertThat(new TreeSet<>(toFieldNames(actual))).as(path).isEqualTo(new TreeSet<>(toFieldNames(contract)));
            contract.fieldNames().forEachRemaining(name -> {
                if (!contract.path(name).isNull() && !actual.path(name).isNull()) {
                    assertSameShape(actual.path(name), contract.path(name), path + "." + name);
                }
            });
        } else if (contract.isArray() && !contract.isEmpty() && !actual.isEmpty()) {
            assertSameShape(actual.get(0), contract.get(0), path + "[0]");
        }
    }

    private static List<String> toFieldNames(JsonNode node) {
        List<String> names = new ArrayList<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }
}
