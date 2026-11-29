package kr.suhsaechan.secbrief.web.feedback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageStorage;
import kr.suhsaechan.secbrief.application.feedback.FeedbackRetentionService;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditLogRepository;
import kr.suhsaechan.secbrief.member.feedback.FeedbackReport;
import kr.suhsaechan.secbrief.member.feedback.FeedbackReportRepository;
import kr.suhsaechan.secbrief.member.feedback.FeedbackStatus;
import kr.suhsaechan.secbrief.web.support.AdminTestAccounts;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

/**
 * 제보 흐름 (DB, #149): 종류 목록 > 접수(사진 다시 인코딩·저장, 진단 가림, 요청 id 헤더) > 입력 거부 > 속도 제한
 * > 관리자 목록·상세·사진·진단 내려받기·상태 바꾸기(감사 기록)·종류 관리·대시보드 > 보관 정리 (저장소는 메모리 가짜)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FeedbackFlowTest extends PostgresContainerTestSupport {

    private static final String FEEDBACK_PATH = "/api/v1/feedback";
    private static final String ADMIN_USERNAME = AdminTestAccounts.randomUsername();
    private static final String REQUEST_ID = "a1b2c3d4-0000-4000-8000-feedbacktest";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private FeedbackReportRepository feedbackReportRepository;
    @Autowired
    private FeedbackRetentionService feedbackRetentionService;
    @Autowired
    private AdminAuditLogRepository adminAuditLogRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @MockitoBean
    private ArticleImageStorage articleImageStorage;

    private final Map<String, byte[]> storedBytesByObjectKey = new ConcurrentHashMap<>();

    @BeforeEach
    void clearReportsAndUseMemoryStorage() {
        jdbcTemplate.update("delete from feedback_report");
        jdbcTemplate.update("delete from feedback_category where code not in ('bug', 'suggestion', 'other')");
        storedBytesByObjectKey.clear();
        given(articleImageStorage.isAvailable()).willReturn(true);
        willAnswer(invocation -> storedBytesByObjectKey.put(invocation.getArgument(0), invocation.getArgument(1)))
                .given(articleImageStorage).store(anyString(), any());
        given(articleImageStorage.read(anyString()))
                .willAnswer(invocation -> Optional.ofNullable(storedBytesByObjectKey.get((String) invocation.getArgument(0))));
        willAnswer(invocation -> storedBytesByObjectKey.remove((String) invocation.getArgument(0)))
                .given(articleImageStorage).delete(anyString());
    }

    @AfterEach
    void clearReports() {
        // 다른 테스트의 대시보드 확인할 일에 새 제보가 남지 않게
        jdbcTemplate.update("delete from feedback_report");
    }

    @Test
    void listsEnabledCategoriesInOrder() throws Exception {
        mockMvc.perform(get(FEEDBACK_PATH + "/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].code").value("bug"))
                .andExpect(jsonPath("$.data[0].isBugReport").value(true))
                .andExpect(jsonPath("$.data[2].code").value("other"));
    }

    @Test
    void receivesReportWithImageAndMaskedDiagnostics() throws Exception {
        submit(reportJson("bug", "기사 상세가 계속 안 열려요", "installation-0001", true), pngImage(1200, 900))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", REQUEST_ID))
                .andExpect(jsonPath("$.data.storedImageCount").value(1));

        FeedbackReport report = feedbackReportRepository.findAll().get(0);
        assertThat(report.getStatus()).isEqualTo(FeedbackStatus.NEW);
        assertThat(report.getCategoryCode()).isEqualTo("bug");
        assertThat(report.getErrorCode()).isEqualTo("APP_TIMEOUT");
        assertThat(report.getScreenPath()).isEqualTo("/articles/1134");
        assertThat(report.getInstallationIdHash()).hasSize(64).doesNotContain("installation");
        assertThat(report.getDiagnosticsJson()).contains("ExponentPushToken[masked]").doesNotContain("secretToken");
        // 다시 인코딩한 JPEG (긴 변 1600 이하, JPEG 시작 바이트)
        assertThat(storedBytesByObjectKey.entrySet()).singleElement().satisfies(entry -> {
            assertThat(entry.getKey()).startsWith("feedback/").endsWith(".jpg");
            assertThat(entry.getValue()[0]).isEqualTo((byte) 0xFF);
            assertThat(entry.getValue()[1]).isEqualTo((byte) 0xD8);
        });
    }

    @Test
    void receivesTextOnlyReportWithDefaultCategoryWhenStorageMissing() throws Exception {
        given(articleImageStorage.isAvailable()).willReturn(false);
        submit(reportJson("", "알림 시간을 고를 수 있으면 좋겠어요", "installation-0002", false), pngImage(400, 300))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.storedImageCount").value(0));

        FeedbackReport report = feedbackReportRepository.findAll().get(0);
        assertThat(report.getCategoryCode()).isEqualTo("other");
        assertThat(report.getDroppedImageCount()).isEqualTo(1);
        assertThat(report.hasDiagnostics()).isFalse();
    }

    @Test
    void rejectsInvalidInput() throws Exception {
        submit(reportJson("nope", "내용", "installation-0003", false)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("FEEDBACK_CATEGORY_NOT_FOUND"));
        submit(reportJson("bug", "   ", "installation-0003", false)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("FEEDBACK_MESSAGE_LENGTH"));
        submit(reportJson("bug", "사진 4장", "installation-0003", false),
                pngImage(200, 200), pngImage(200, 200), pngImage(200, 200), pngImage(200, 200))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("FEEDBACK_IMAGE_COUNT_EXCEEDED"));
        submit(reportJson("bug", "사진이 아님", "installation-0003", false),
                new MockMultipartFile("images", "fake.jpg", "image/jpeg", "not an image".getBytes()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("FEEDBACK_IMAGE_INVALID"));
        mockMvc.perform(multipart(FEEDBACK_PATH).param("report", "{not json"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("MESSAGE_NOT_READABLE"));
        assertThat(feedbackReportRepository.count()).isZero();
        assertThat(storedBytesByObjectKey).isEmpty();
    }

    @Test
    void limitsReportsPerDevicePerHour() throws Exception {
        for (int reportIndex = 0; reportIndex < 5; reportIndex++) {
            submit(reportJson("suggestion", "의견 " + reportIndex, "installation-rate", false)).andExpect(status().isOk());
        }
        submit(reportJson("suggestion", "의견 6", "installation-rate", false))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.errorCode").value("FEEDBACK_RATE_LIMITED"));
        // 다른 기기는 받음
        submit(reportJson("suggestion", "다른 기기", "installation-other", false)).andExpect(status().isOk());
    }

    @Test
    void adminSeesListDetailImageDiagnosticsAndChangesStatus() throws Exception {
        submit(reportJson("bug", "기사 상세가 계속 안 열려요", "installation-0004", true), pngImage(800, 600))
                .andExpect(status().isOk());
        FeedbackReport report = feedbackReportRepository.findAll().get(0);
        long imageId = feedbackReportRepository.findWithImagesById(report.getId()).orElseThrow().getImages().get(0).getId();

        getAsAdmin("/admin").andExpect(content().string(containsString("새 제보가 1건 있어요")));
        getAsAdmin("/admin/feedback").andExpect(status().isOk())
                .andExpect(content().string(containsString("기사 상세가 계속 안 열려요")))
                .andExpect(content().string(containsString("APP_TIMEOUT")));
        // 서버 로그의 요청 id 로 제보 찾기
        getAsAdmin("/admin/feedback?requestId=req-feedback-0002").andExpect(content().string(containsString("#" + report.getId())));
        getAsAdmin("/admin/feedback?requestId=req-none-9999").andExpect(content().string(containsString("조건에 맞는 제보가 없어요")));
        getAsAdmin("/admin/feedback/" + report.getId()).andExpect(status().isOk())
                .andExpect(content().string(containsString("타임라인")))
                .andExpect(content().string(containsString("req-feedback-0002")))
                .andExpect(content().string(containsString("/articles/1134")))
                .andExpect(content().string(containsString("Pixel 9")))
                // 진단의 요청 id > 서버 로그 화면 바로 가기 (#150)
                .andExpect(content().string(containsString("/admin/logs?tab=entries&amp;range=7d&amp;level=TRACE&amp;requestId=req-feedback-0002")))
                // 글 카드가 처리 카드 높이로 늘어나지 않게 (#162)
                .andExpect(content().string(containsString("grid items-start gap-6")));
        getAsAdmin("/admin/feedback/" + report.getId() + "/images/" + imageId)
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_JPEG));
        getAsAdmin("/admin/feedback/" + report.getId() + "/diagnostics.json")
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("secbrief-feedback-" + report.getId())))
                .andExpect(jsonPath("$.schemaVersion").value(1));

        mockMvc.perform(post("/admin/feedback/" + report.getId() + "/handling").with(user(ADMIN_USERNAME).roles("ADMIN")).with(csrf())
                        .param("status", "IN_PROGRESS").param("memo", "Pixel 9 에서 재현함"))
                .andExpect(flash().attribute("flashMessage", containsString("확인 중")));
        FeedbackReport changedReport = feedbackReportRepository.findById(report.getId()).orElseThrow();
        assertThat(changedReport.getStatus()).isEqualTo(FeedbackStatus.IN_PROGRESS);
        assertThat(changedReport.getAdminMemo()).isEqualTo("Pixel 9 에서 재현함");
        assertThat(changedReport.getStatusChangedAt()).isNotNull();
        assertThat(adminAuditLogRepository.findAllByOrderByIdDesc(PageRequest.of(0, 1)).getContent().get(0).getAction())
                .isEqualTo(AdminAuditAction.FEEDBACK_HANDLING_CHANGE);
        getAsAdmin("/admin/feedback?status=IN_PROGRESS").andExpect(content().string(containsString("#" + report.getId())));
    }

    @Test
    void adminRendersEmptyPagesAndManagesCategories() throws Exception {
        getAsAdmin("/admin/feedback").andExpect(status().isOk()).andExpect(content().string(containsString("조건에 맞는 제보가 없어요")));
        getAsAdmin("/admin/feedback/categories").andExpect(status().isOk()).andExpect(content().string(containsString("버그 제보")));
        getAsAdmin("/admin/feedback/999999").andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/admin/feedback/categories").with(user(ADMIN_USERNAME).roles("ADMIN")).with(csrf())
                        .param("code", "content-error").param("name", "내용 오류").param("description", "버전이 원문과 달라요")
                        .param("sortOrder", "15"))
                .andExpect(flash().attribute("flashMessage", containsString("내용 오류")));
        mockMvc.perform(get(FEEDBACK_PATH + "/categories")).andExpect(jsonPath("$.data[1].code").value("content-error"));
        mockMvc.perform(post("/admin/feedback/categories").with(user(ADMIN_USERNAME).roles("ADMIN")).with(csrf())
                        .param("code", "Bad Code").param("name", "x"))
                .andExpect(flash().attribute("flashError", containsString("FEEDBACK_CATEGORY_CODE_INVALID")));

        long categoryId = jdbcTemplate.queryForObject("select id from feedback_category where code = 'content-error'", Long.class);
        mockMvc.perform(post("/admin/feedback/categories/" + categoryId).with(user(ADMIN_USERNAME).roles("ADMIN")).with(csrf())
                        .param("name", "내용 오류").param("sortOrder", "15"))
                .andExpect(flash().attribute("flashMessage", containsString("저장했어요")));
        // 끈 종류는 앱 목록에서 빠지고 접수도 거부
        mockMvc.perform(get(FEEDBACK_PATH + "/categories")).andExpect(jsonPath("$.data.length()").value(3));
        submit(reportJson("content-error", "꺼진 종류", "installation-0005", false))
                .andExpect(jsonPath("$.errorCode").value("FEEDBACK_CATEGORY_NOT_FOUND"));
    }

    @Test
    void deletesReportsAndImagesPastRetention() throws Exception {
        submit(reportJson("bug", "오래된 제보", "installation-0006", false), pngImage(300, 300)).andExpect(status().isOk());
        submit(reportJson("bug", "새 제보", "installation-0006", false)).andExpect(status().isOk());
        jdbcTemplate.update("update feedback_report set created_at = now() - interval '181 days' where message = '오래된 제보'");

        assertThat(feedbackRetentionService.deleteExpiredReports()).isEqualTo(1);
        assertThat(feedbackReportRepository.findAll()).extracting(FeedbackReport::getMessage).containsExactly("새 제보");
        assertThat(storedBytesByObjectKey).isEmpty();
        assertThat(jdbcTemplate.queryForObject("select count(*) from feedback_image", Long.class)).isZero();
    }

    private ResultActions submit(String reportJson, MockMultipartFile... images) throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart(FEEDBACK_PATH);
        for (MockMultipartFile image : images) {
            request.file(image);
        }
        return mockMvc.perform(request.param("report", reportJson).header("X-Request-Id", REQUEST_ID));
    }

    private ResultActions getAsAdmin(String path) throws Exception {
        return mockMvc.perform(get(path).with(user(ADMIN_USERNAME).roles("ADMIN")));
    }

    // 앱이 보내는 report 칸 모양 (진단 켬: 푸시 토큰이 섞인 로그 포함, 서버가 한 번 더 가림)
    private static String reportJson(String categoryCode, String message, String installationId, boolean hasDiagnostics) {
        String diagnostics = !hasDiagnostics ? "null" : """
                {"schemaVersion":1,"collectedAt":"2026-11-29T03:00:05.000Z",
                 "device":{"platform":"ANDROID","osVersion":"16","model":"Pixel 9"},
                 "breadcrumbs":[{"at":"2026-11-29T03:00:03.000Z","path":"/articles/1134"}],
                 "apiCalls":[{"at":"2026-11-29T03:00:04.000Z","method":"GET","path":"/api/v1/articles/1134","status":0,
                              "errorCode":"APP_TIMEOUT","requestId":"req-feedback-0002"}],
                 "logs":[{"at":"2026-11-29T03:00:04.200Z","level":"warn","message":"push ExponentPushToken[secretToken]"}]}
                """;
        return """
                {"categoryCode":"%s","message":"%s","replyEmail":"reply@example.com","installationId":"%s",
                 "app":{"version":"0.10.1","buildNumber":"23"},"device":{"platform":"ANDROID","osVersion":"16","model":"Pixel 9"},
                 "errorCode":"APP_TIMEOUT","screenPath":"/articles/1134?focus=x","diagnostics":%s,"futureField":1}
                """.formatted(categoryCode, message, installationId, diagnostics);
    }

    private static MockMultipartFile pngImage(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream pngBytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", pngBytes);
        return new MockMultipartFile("images", "screen.png", "image/png", pngBytes.toByteArray());
    }
}
