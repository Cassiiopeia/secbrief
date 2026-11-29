package kr.suhsaechan.secbrief.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageStorage;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditLogRepository;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.constant.PushPlatform;
import kr.suhsaechan.secbrief.member.dto.PushDeviceRegisterRequest;
import kr.suhsaechan.secbrief.member.dto.QuietHoursRequest;
import kr.suhsaechan.secbrief.member.constant.NoticeTargetPlatform;
import kr.suhsaechan.secbrief.member.entity.NoticeDisplay;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.push.PushMessage;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.member.repository.HeldPushRepository;
import kr.suhsaechan.secbrief.member.repository.NoticeDisplayRepository;
import kr.suhsaechan.secbrief.member.repository.NoticeImageOrphanRepository;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import kr.suhsaechan.secbrief.member.repository.PushTicketRepository;
import kr.suhsaechan.secbrief.member.service.PushDeviceService;
import kr.suhsaechan.secbrief.web.support.AdminTestAccounts;
import kr.suhsaechan.secbrief.web.support.ImageStorageStub;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 공지사항 관리 (DB): 올리기(푸시 없이 / 푸시도: 깨어 있는 기기는 발송, 방해 금지 기기는 보류), 입력 검증(쓴 내용 유지),
 * 고치기·고정·삭제 + 감사 기록, 예약 공지(푸시 거부·예약 상태), 모달·이미지(교체·빼기·삭제 정리·지우기 실패 기록), 화면(빈 표·행·필터·쓰기·고치기) (발송기·저장소는 가짜, #130)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminNoticeManagementTest extends PostgresContainerTestSupport {

    private static final String NOTICES_PATH = "/admin/notices";
    private static final String AWAKE_TOKEN = "ExponentPushToken[notice-awake]";
    private static final String QUIET_TOKEN = "ExponentPushToken[notice-quiet]";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private NotificationRepository notificationRepository;
    @Autowired
    private HeldPushRepository heldPushRepository;
    @Autowired
    private PushDeviceRepository pushDeviceRepository;
    @Autowired
    private PushTicketRepository pushTicketRepository;
    @Autowired
    private PushDeviceService pushDeviceService;
    @Autowired
    private AdminAuditLogRepository adminAuditLogRepository;
    @Autowired
    private NoticeDisplayRepository noticeDisplayRepository;
    @Autowired
    private NoticeImageOrphanRepository noticeImageOrphanRepository;
    @MockitoBean
    private PushSender pushSender;
    @MockitoBean
    private ArticleImageStorage imageStorage;

    private ImageStorageStub imageStorageStub;

    private final String adminUsername = AdminTestAccounts.randomUsername();

    @BeforeEach
    void clearTablesAndEnableSender() {
        pushTicketRepository.deleteAll();
        pushDeviceRepository.deleteAll();
        noticeImageOrphanRepository.deleteAll();
        noticeDisplayRepository.deleteAll();
        notificationRepository.deleteAll();
        imageStorageStub = ImageStorageStub.install(imageStorage);
        given(pushSender.isAvailable()).willReturn(true);
        given(pushSender.send(anyList())).willAnswer(invocation -> {
            List<PushMessage> pushMessages = invocation.getArgument(0);
            return pushMessages.stream()
                    .map(pushMessage -> PushSendOutcome.accepted(pushMessage.pushToken(), "ticket-" + pushMessage.pushToken()))
                    .toList();
        });
    }

    @Test
    void publishesNoticeWithoutPushKeepingLineBreaks() throws Exception {
        // 브라우저 textarea 는 CRLF 로 보냄: LF 로 저장 (#87)
        postNotice("서비스 점검 안내", "11월 30일 새벽 2시에 점검해요.\r\n10분이면 끝나요.", "", true, false)
                .andExpect(redirectedUrl(NOTICES_PATH))
                .andExpect(flash().attribute("flashMessage", "공지사항을 올렸어요"));

        Notification notice = notificationRepository.findAll().get(0);
        assertThat(notice.getKind()).isEqualTo(NotificationKind.NOTICE);
        assertThat(notice.getBody()).isEqualTo("11월 30일 새벽 2시에 점검해요.\n10분이면 끝나요.");
        assertThat(notice.isPinned()).isTrue();
        assertThat(notice.getLinkUrl()).isNull();
        assertThat(notice.getPushedAt()).isNull();
        verify(pushSender, never()).send(anyList());
        assertThat(latestAuditAction()).isEqualTo(AdminAuditAction.NOTICE_CREATE);
    }

    @Test
    void sendsNoticePushToAwakeDevicesAndHoldsForQuietDevices() throws Exception {
        LocalTime nowTime = LocalTime.now(ZoneOffset.UTC);
        register(AWAKE_TOKEN, new QuietHoursRequest(false, LocalTime.of(22, 0), LocalTime.of(8, 0), "UTC"));
        register(QUIET_TOKEN, new QuietHoursRequest(true, nowTime.minusHours(1), nowTime.plusHours(1), "UTC"));

        postNotice("새 기능: 알림함", "받은 알림을 알림함에서 다시 볼 수 있어요.", "https://secbrief.suhsaechan.kr", false, true)
                .andExpect(flash().attribute("flashMessage", containsString("기기 1대에 알림을 보냈어요")))
                .andExpect(flash().attribute("flashMessage", containsString("방해 금지 시간인 1대는 끝나면 보내요")));

        ArgumentCaptor<List<PushMessage>> sentMessages = ArgumentCaptor.captor();
        verify(pushSender).send(sentMessages.capture());
        Notification notice = notificationRepository.findAll().get(0);
        assertThat(sentMessages.getValue()).singleElement().satisfies(pushMessage -> {
            assertThat(pushMessage.pushToken()).isEqualTo(AWAKE_TOKEN);
            assertThat(pushMessage.title()).isEqualTo("새 기능: 알림함");
            assertThat(pushMessage.data()).containsEntry("notificationKind", "NOTICE")
                    .containsEntry("notificationId", String.valueOf(notice.getId()));
        });
        assertThat(notice.getPushedAt()).isNotNull();
        assertThat(heldPushRepository.findAll()).singleElement()
                .satisfies(heldPush -> assertThat(heldPush.getNotificationId()).isEqualTo(notice.getId()));
    }

    @Test
    void rejectsInvalidInputAndKeepsWrittenText() throws Exception {
        postNotice("", "본문", "", false, false)
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("NOTICE_TITLE_LENGTH")));
        postNotice("링크 안내", "본문은 그대로 남아요", "javascript:alert(1)", false, false)
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("NOTICE_LINK_URL_INVALID")))
                .andExpect(content().string(containsString("본문은 그대로 남아요")));
        mockMvc.perform(noticeRequest(multipart(NOTICES_PATH)).param("title", "경로 안내").param("body", "본문")
                        .param("callToActionKind", "APP_ROUTE").param("callToActionTarget", "//evil.example"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("NOTICE_CTA_APP_ROUTE_INVALID")))
                .andExpect(content().string(containsString("경로 안내")));
        mockMvc.perform(noticeRequest(multipart(NOTICES_PATH).file(imageFile("<svg/>".getBytes())))
                        .param("title", "이미지 안내").param("body", "본문"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("NOTICE_IMAGE_INVALID")))
                .andExpect(content().string(containsString("고른 이미지는 다시 골라 주세요")));
        assertThat(notificationRepository.count()).isZero();
    }

    @Test
    void updatesPinsAndDeletesNoticeWithAuditLogs() throws Exception {
        postNotice("점검 안내", "본문", "", false, false);
        Long noticeId = notificationRepository.findAll().get(0).getId();

        mockMvc.perform(post(NOTICES_PATH + "/" + noticeId).with(user(adminUsername).roles("ADMIN")).with(csrf())
                        .param("title", "점검 안내 (시간 변경)").param("body", "새 본문")
                        .param("callToActionKind", "WEB_URL").param("callToActionTarget", "https://example.com/notice"))
                .andExpect(redirectedUrl(NOTICES_PATH));
        Notification updatedNotice = notificationRepository.findById(noticeId).orElseThrow();
        assertThat(updatedNotice.getTitle()).isEqualTo("점검 안내 (시간 변경)");
        assertThat(updatedNotice.getLinkUrl()).isEqualTo("https://example.com/notice");
        assertThat(latestAuditAction()).isEqualTo(AdminAuditAction.NOTICE_UPDATE);

        mockMvc.perform(post(NOTICES_PATH + "/" + noticeId + "/pin").with(user(adminUsername).roles("ADMIN")).with(csrf())
                        .param("pinned", "true"))
                .andExpect(flash().attribute("flashMessage", "공지사항을 맨 위에 고정했어요"));
        assertThat(notificationRepository.findById(noticeId).orElseThrow().isPinned()).isTrue();

        mockMvc.perform(post(NOTICES_PATH + "/" + noticeId + "/delete").with(user(adminUsername).roles("ADMIN")).with(csrf()))
                .andExpect(flash().attribute("flashMessage", "공지사항을 삭제했어요"));
        assertThat(notificationRepository.existsById(noticeId)).isFalse();
        assertThat(latestAuditAction()).isEqualTo(AdminAuditAction.NOTICE_DELETE);

        mockMvc.perform(post(NOTICES_PATH + "/" + noticeId + "/delete").with(user(adminUsername).roles("ADMIN")).with(csrf()))
                .andExpect(flash().attribute("flashError", containsString("RESOURCE_NOT_FOUND")));
    }

    @Test
    void rendersNoticeAndAlertHistoryPages() throws Exception {
        register(AWAKE_TOKEN, null);
        postNotice("이용 안내", "본문", "", true, false);
        Long noticeId = notificationRepository.findAll().get(0).getId();

        getAsAdmin(NOTICES_PATH).andExpect(status().isOk())
                .andExpect(content().string(containsString("새 공지 쓰기")))
                .andExpect(content().string(containsString("이용 안내")))
                .andExpect(content().string(containsString("알림함만")))
                .andExpect(content().string(containsString("href=\"/admin/alerts\"")));
        getAsAdmin(NOTICES_PATH + "/new").andExpect(status().isOk())
                .andExpect(content().string(containsString("알림을 켠 기기 1대가 받아요")))
                .andExpect(content().string(containsString("모달로 띄우기")))
                .andExpect(content().string(containsString("enctype=\"multipart/form-data\"")))
                .andExpect(content().string(containsString("data-notice-preview")));
        getAsAdmin(NOTICES_PATH + "/" + noticeId + "/edit").andExpect(status().isOk())
                .andExpect(content().string(containsString("공지사항 고치기")))
                .andExpect(content().string(containsString("고친 내용을 다시 보여 주기")))
                .andExpect(content().string(containsString("모달 보임")));
        getAsAdmin(NOTICES_PATH + "?status=SHOWING").andExpect(status().isOk())
                .andExpect(content().string(containsString("이 상태의 공지가 없어요")));
        getAsAdmin("/admin/alerts").andExpect(status().isOk())
                .andExpect(content().string(containsString("최근 30일 동안 보낸 긴급 알림이 없어요")));
        // 기록 행 (종류 배지·본문)
        notificationRepository.save(Notification.createAlert(AlertCategory.KEV, "악용 중인 취약점이 확인됐어요",
                "CVE-2026-0001: 예시 인증 우회", List.of(), java.time.Instant.now()));
        getAsAdmin("/admin/alerts").andExpect(status().isOk())
                .andExpect(content().string(containsString("악용 중인 취약점")))
                .andExpect(content().string(containsString("CVE-2026-0001: 예시 인증 우회")));
        // 쪽 번호 목록 (#129): 범위 밖 쪽도 화면은 열림
        getAsAdmin("/admin/alerts?page=99").andExpect(status().isOk())
                .andExpect(content().string(containsString("전체 1건")));
    }

    @Test
    void savesModalSettingsImageAndShowsAgainOnlyWhenAsked() throws Exception {
        mockMvc.perform(noticeRequest(multipart(NOTICES_PATH).file(imageFile(ImageStorageStub.toPngBytes(2400, 1200))))
                        .param("title", "점검 안내").param("body", "새벽 2시에 점검해요.").param("isModalEnabled", "true")
                        .param("displayStartsAt", "2026-11-01T09:00").param("displayEndsAt", "2099-12-31T09:00")
                        .param("priority", "70").param("targetPlatform", "IOS").param("imageAltText", "점검 시간표")
                        .param("callToActionKind", "APP_ROUTE").param("callToActionLabel", "경보 보기")
                        .param("callToActionTarget", "/alert-level"))
                .andExpect(redirectedUrl(NOTICES_PATH));
        Notification notice = notificationRepository.findAll().get(0);
        NoticeDisplay display = noticeDisplayRepository.findById(notice.getId()).orElseThrow();
        assertThat(display.isModalEnabled()).isTrue();
        assertThat(display.getPriority()).isEqualTo(70);
        assertThat(display.getTargetPlatform()).isEqualTo(NoticeTargetPlatform.IOS);
        assertThat(display.getCtaAppRoute()).isEqualTo("/alert-level");
        assertThat(notice.getLinkUrl()).isNull();
        assertThat(display.getImageWidth()).isEqualTo(1200);
        assertThat(display.getImageHeight()).isEqualTo(600);
        String firstImageKey = display.getImageObjectKey();
        assertThat(imageStorageStub.storedBytesByObjectKey()).containsOnlyKeys(firstImageKey);
        getAsAdmin(NOTICES_PATH).andExpect(content().string(containsString("노출 중")))
                .andExpect(content().string(containsString("iOS · 우선순위 70 · 1판")))
                .andExpect(content().string(containsString("모달 내리기")));

        // 오타 고치기: 판 그대로 / 다시 보여 주기 + 새 이미지: 판 +1, 이전 이미지는 저장소에서 지움
        updateNotice(notice.getId(), false, imageFile(null)).andExpect(redirectedUrl(NOTICES_PATH));
        assertThat(noticeDisplayRepository.findById(notice.getId()).orElseThrow().getContentVersion()).isEqualTo(1);
        updateNotice(notice.getId(), true, imageFile(ImageStorageStub.toPngBytes(800, 800)))
                .andExpect(flash().attribute("flashMessage", containsString("다시 보여요")));
        NoticeDisplay updatedDisplay = noticeDisplayRepository.findById(notice.getId()).orElseThrow();
        assertThat(updatedDisplay.getContentVersion()).isEqualTo(2);
        assertThat(updatedDisplay.getImageObjectKey()).isNotEqualTo(firstImageKey);
        assertThat(imageStorageStub.storedBytesByObjectKey()).containsOnlyKeys(updatedDisplay.getImageObjectKey());
        assertThat(noticeImageOrphanRepository.count()).isZero();

        // 모달 내리기: 모달만 꺼지고 기간·우선순위·대상은 남음
        mockMvc.perform(noticeRequest(post(NOTICES_PATH + "/" + notice.getId() + "/modal-off")))
                .andExpect(flash().attribute("flashMessage", containsString("모달을 내렸어요")));
        NoticeDisplay takenDownDisplay = noticeDisplayRepository.findById(notice.getId()).orElseThrow();
        assertThat(takenDownDisplay.isModalEnabled()).isFalse();
        assertThat(takenDownDisplay.getPriority()).isEqualTo(70);
        assertThat(takenDownDisplay.getTargetPlatform()).isEqualTo(NoticeTargetPlatform.IOS);
    }

    @Test
    void keepsOrphanRecordWhenStorageDeleteFailsAndCleansUpLater() throws Exception {
        mockMvc.perform(noticeRequest(multipart(NOTICES_PATH).file(imageFile(ImageStorageStub.toPngBytes(600, 400))))
                        .param("title", "이미지 공지").param("body", "본문"))
                .andExpect(redirectedUrl(NOTICES_PATH));
        Long noticeId = notificationRepository.findAll().get(0).getId();

        imageStorageStub.setDeleteFailing(true);
        mockMvc.perform(noticeRequest(post(NOTICES_PATH + "/" + noticeId + "/delete")))
                .andExpect(flash().attribute("flashMessage", "공지사항을 삭제했어요"));
        assertThat(notificationRepository.existsById(noticeId)).isFalse();
        assertThat(noticeDisplayRepository.existsById(noticeId)).isFalse();
        assertThat(imageStorageStub.storedBytesByObjectKey()).hasSize(1);
        assertThat(noticeImageOrphanRepository.findAll()).singleElement()
                .satisfies(orphan -> assertThat(orphan.getLastFailedAt()).isNotNull());
        getAsAdmin(NOTICES_PATH).andExpect(content().string(containsString("아직 지우지 못한 공지 이미지가 1개")));

        imageStorageStub.setDeleteFailing(false);
        mockMvc.perform(noticeRequest(post(NOTICES_PATH + "/image-cleanup")))
                .andExpect(flash().attribute("flashMessage", "남은 이미지 1개를 지웠어요"));
        assertThat(imageStorageStub.storedBytesByObjectKey()).isEmpty();
        assertThat(noticeImageOrphanRepository.count()).isZero();
        assertThat(latestAuditAction()).isEqualTo(AdminAuditAction.NOTICE_IMAGE_CLEANUP);
    }

    @Test
    void removesImageOnRequestAndReadsNoticeWithoutDisplayRow() throws Exception {
        mockMvc.perform(noticeRequest(multipart(NOTICES_PATH).file(imageFile(ImageStorageStub.toPngBytes(600, 400))))
                .param("title", "이미지 공지").param("body", "본문"));
        Long noticeId = notificationRepository.findAll().get(0).getId();
        mockMvc.perform(noticeRequest(post(NOTICES_PATH + "/" + noticeId)).param("title", "이미지 공지").param("body", "본문")
                        .param("shouldRemoveImage", "true"))
                .andExpect(redirectedUrl(NOTICES_PATH));
        assertThat(noticeDisplayRepository.findById(noticeId).orElseThrow().hasImage()).isFalse();
        assertThat(imageStorageStub.storedBytesByObjectKey()).isEmpty();

        // 배포 전환 중 이전 서버가 올린 공지 (표시 설정 행 없음): 표·고치기가 기본값으로 열림
        Notification oldServerNotice = notificationRepository.save(Notification.createNotice("이전 서버 공지", "본문", null,
                false, java.time.Instant.now()));
        getAsAdmin(NOTICES_PATH + "?status=INBOX_ONLY").andExpect(status().isOk())
                .andExpect(content().string(containsString("이전 서버 공지")));
        getAsAdmin(NOTICES_PATH + "/" + oldServerNotice.getId() + "/edit").andExpect(status().isOk());
        mockMvc.perform(noticeRequest(post(NOTICES_PATH + "/" + oldServerNotice.getId())).param("title", "이전 서버 공지")
                        .param("body", "본문").param("isModalEnabled", "true"))
                .andExpect(redirectedUrl(NOTICES_PATH));
        assertThat(noticeDisplayRepository.findById(oldServerNotice.getId()).orElseThrow().isModalEnabled()).isTrue();
    }

    @Test
    void rejectsPushForScheduledNoticeAndCountsItAsScheduled() throws Exception {
        String startsAt = LocalDateTime.now(SeoulCalendar.SEOUL).plusDays(1)
                .withSecond(0).withNano(0).toString();
        mockMvc.perform(noticeRequest(multipart(NOTICES_PATH)).param("title", "예약 공지").param("body", "본문")
                        .param("displayStartsAt", startsAt).param("sendPush", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("NOTICE_PUSH_SCHEDULED")));
        verify(pushSender, never()).send(anyList());
        assertThat(notificationRepository.count()).isZero();

        // 푸시 없이 올리면 예약 (모달을 켜지 않아도)
        mockMvc.perform(noticeRequest(multipart(NOTICES_PATH)).param("title", "예약 공지").param("body", "본문")
                        .param("displayStartsAt", startsAt))
                .andExpect(redirectedUrl(NOTICES_PATH));
        getAsAdmin(NOTICES_PATH + "?status=SCHEDULED").andExpect(content().string(containsString("예약 공지")));
        getAsAdmin(NOTICES_PATH + "?status=INBOX_ONLY").andExpect(content().string(containsString("이 상태의 공지가 없어요")));
    }

    private ResultActions updateNotice(long noticeId, boolean shouldShowAgain, MockMultipartFile image) throws Exception {
        MockHttpServletRequestBuilder request = noticeRequest(multipart(NOTICES_PATH + "/" + noticeId).file(image))
                .param("title", "점검 안내 (고침)").param("body", "새벽 2시에 점검해요.").param("isModalEnabled", "true")
                .param("displayStartsAt", "2026-11-01T09:00").param("priority", "70").param("targetPlatform", "IOS");
        if (shouldShowAgain) {
            request.param("shouldShowAgain", "true");
        }
        return mockMvc.perform(request);
    }

    private void register(String pushToken, QuietHoursRequest quietHours) {
        pushDeviceService.register(new PushDeviceRegisterRequest(pushToken, PushPlatform.ANDROID, Set.of(AlertCategory.KEV), quietHours));
    }

    private AdminAuditAction latestAuditAction() {
        return adminAuditLogRepository.findAllByOrderByIdDesc(PageRequest.of(0, 1)).getContent().get(0).getAction();
    }

    private ResultActions getAsAdmin(String path) throws Exception {
        return mockMvc.perform(get(path).with(user(adminUsername).roles("ADMIN")));
    }

    private ResultActions postNotice(String title, String body, String linkUrl, boolean isPinned, boolean shouldSendPush)
            throws Exception {
        MockHttpServletRequestBuilder request = noticeRequest(multipart(NOTICES_PATH))
                .param("title", title).param("body", body)
                .param("callToActionKind", linkUrl.isEmpty() ? "NONE" : "WEB_URL").param("callToActionTarget", linkUrl);
        if (isPinned) {
            request.param("isPinned", "true");
        }
        if (shouldSendPush) {
            request.param("sendPush", "true");
        }
        return mockMvc.perform(request);
    }

    private MockHttpServletRequestBuilder noticeRequest(MockHttpServletRequestBuilder request) {
        return request.with(user(adminUsername).roles("ADMIN")).with(csrf());
    }

    // imageBytes null: 파일을 고르지 않은 칸 (빈 파일)
    private static MockMultipartFile imageFile(byte[] imageBytes) {
        return new MockMultipartFile("image", imageBytes == null ? "" : "notice.png", "image/png",
                imageBytes == null ? new byte[0] : imageBytes);
    }
}
