package kr.suhsaechan.secbrief.web.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.classification.ArticleClassificationService;
import kr.suhsaechan.secbrief.advisory.constant.ArticleImportance;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.policy.ArticleDraft;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.notification.UrgentAlertDispatchService;
import kr.suhsaechan.secbrief.application.review.alert.AlertMismatchReviewKindHandler;
import kr.suhsaechan.secbrief.common.review.ReviewActionInput;
import kr.suhsaechan.secbrief.common.review.ReviewQueueService;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.AlertDeliveryMode;
import kr.suhsaechan.secbrief.member.constant.PushPlatform;
import kr.suhsaechan.secbrief.member.dto.DigestSettingsRequest;
import kr.suhsaechan.secbrief.member.dto.InterestsRequest;
import kr.suhsaechan.secbrief.member.dto.PushDeviceRegisterRequest;
import kr.suhsaechan.secbrief.member.dto.QuietHoursRequest;
import kr.suhsaechan.secbrief.member.push.PushMessage;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import kr.suhsaechan.secbrief.member.service.PushDeviceService;
import kr.suhsaechan.secbrief.web.support.ContractShapes;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.AfterEach;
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

/**
 * 알림 피드백 흐름 (#165, DB): 사유 목록 > 관련 없어요(기기 단위 1번만 셈) > 보내게 한 관심 기술 응답
 * > 공통 검토 큐 ALERT_MISMATCH 근거 > 처리(별칭 빼기·기사 태그 빼기), 거부 3가지 (발송기는 가짜)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationFeedbackFlowTest extends PostgresContainerTestSupport {

    private static final String DEVICE_TOKEN = "ExponentPushToken[feedback-device]";
    private static final String FEEDBACK_PATH = "/api/v1/notifications/{notificationId}/feedback";
    private static final String FORTINET_CODE = "fortinet";
    private static final String ADMIN_ACTOR = "tester";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private UrgentAlertDispatchService urgentAlertDispatchService;
    @Autowired
    private PushDeviceService pushDeviceService;
    @Autowired
    private PushDeviceRepository pushDeviceRepository;
    @Autowired
    private NotificationRepository notificationRepository;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private ArticleClassificationService articleClassificationService;
    @Autowired
    private ReviewQueueService reviewQueueService;
    @Autowired
    private TagCatalogProvider tagCatalogProvider;
    @MockitoBean
    private PushSender pushSender;

    // 시드 카탈로그를 바꾸는 시험이라 끝나면 되돌림 (다른 시험이 같은 DB 를 씀)
    private String originalFortinetMatchTerms;

    @BeforeEach
    void clearTablesAndAcceptEverySend() {
        jdbcTemplate.update("delete from review_item where kind_code = ?", AlertMismatchReviewKindHandler.KIND_CODE);
        notificationRepository.deleteAll();
        pushDeviceRepository.deleteAll();
        articleRepository.deleteAll();
        originalFortinetMatchTerms = jdbcTemplate.queryForObject(
                "select match_terms from catalog_tag where kind = 'PRODUCT' and code = ?", String.class, FORTINET_CODE);
        given(pushSender.isAvailable()).willReturn(true);
        given(pushSender.send(anyList())).willAnswer(invocation -> {
            List<PushMessage> pushMessages = invocation.getArgument(0);
            return pushMessages.stream()
                    .map(pushMessage -> PushSendOutcome.accepted(pushMessage.pushToken(), "ticket-" + System.nanoTime()))
                    .toList();
        });
    }

    @AfterEach
    void restoreCatalog() {
        jdbcTemplate.update("update catalog_tag set match_terms = ? where kind = 'PRODUCT' and code = ?",
                originalFortinetMatchTerms, FORTINET_CODE);
        tagCatalogProvider.invalidate();
    }

    @Test
    void listsReasonsInServerOrder() throws Exception {
        String responseBody = mockMvc.perform(get("/api/v1/notification-feedback/reasons"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reasons[0].code").value("NOT_USED"))
                .andExpect(jsonPath("$.data.reasons[0].label").value("안 쓰는 제품이에요"))
                .andExpect(jsonPath("$.data.reasons.length()").value(4))
                .andReturn().getResponse().getContentAsString();
        ContractShapes.assertSameShape(objectMapper.readTree(responseBody).path("data"),
                ContractShapes.readContract(objectMapper, "notification-feedback-reasons.json"));
    }

    @Test
    void returnsInterestLinkAndCountsMismatchOncePerDevice() throws Exception {
        NotifiedInterestAlert alert = dispatchFortinetInterestAlert();

        String responseBody = mockMvc.perform(post(FEEDBACK_PATH, alert.notificationId()).contentType(MediaType.APPLICATION_JSON)
                        .content(toFeedbackJson("NOT_RELEVANT", "NOT_USED", DEVICE_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.kind").value("NOT_RELEVANT"))
                .andExpect(jsonPath("$.data.interestLinks[0].kind").value("PRODUCT"))
                .andExpect(jsonPath("$.data.interestLinks[0].code").value(FORTINET_CODE))
                .andExpect(jsonPath("$.data.interestLinks[0].name").value("Fortinet"))
                .andExpect(jsonPath("$.data.interestLinks[0].isSubscribed").value(true))
                .andExpect(jsonPath("$.data.alertCategories").isEmpty())
                .andReturn().getResponse().getContentAsString();
        ContractShapes.assertSameShape(objectMapper.readTree(responseBody).path("data"),
                ContractShapes.readContract(objectMapper, "notification-feedback.json"));

        String targetKey = "PRODUCT:" + FORTINET_CODE + ":article:" + alert.articleId();
        assertThat(findEvidenceCount(targetKey)).isEqualTo(1);

        // 같은 기기가 사유를 바꿔 다시 눌러도 1행·근거 1번
        mockMvc.perform(post(FEEDBACK_PATH, alert.notificationId()).contentType(MediaType.APPLICATION_JSON)
                        .content(toFeedbackJson("NOT_RELEVANT", "WRONG_PRODUCT", DEVICE_TOKEN)))
                .andExpect(status().isOk());
        assertThat(findEvidenceCount(targetKey)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("select reason_code from notification_feedback where notification_id = ?",
                String.class, alert.notificationId())).isEqualTo("WRONG_PRODUCT");

        // 토큰 없는 앱: 건수만 남기고 관심 기술은 알려 주지 않음
        mockMvc.perform(post(FEEDBACK_PATH, alert.notificationId()).contentType(MediaType.APPLICATION_JSON)
                        .content(toFeedbackJson("NOT_RELEVANT", "NOT_USED", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.interestLinks").isEmpty());
        assertThat(jdbcTemplate.queryForObject("select count(*) from notification_feedback where notification_id = ?",
                Long.class, alert.notificationId())).isEqualTo(2);
        assertThat(findEvidenceCount(targetKey)).isEqualTo(1);
        // 개인 식별 값 없음: 근거 예시는 사유 이름
        assertThat(jdbcTemplate.queryForList("select sample_text from review_item_evidence e join review_item i "
                + "on i.id = e.item_id where i.target_key = ?", String.class, targetKey)).containsExactly("안 쓰는 제품이에요");
    }

    @Test
    void findsInterestLinksOfThisDeviceWithoutSaving() throws Exception {
        NotifiedInterestAlert alert = dispatchFortinetInterestAlert();
        String path = "/api/v1/notifications/{notificationId}/interest-links";

        mockMvc.perform(post(path, alert.notificationId()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pushToken\":\"" + DEVICE_TOKEN + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.interestLinks[0].kind").value("PRODUCT"))
                .andExpect(jsonPath("$.data.interestLinks[0].code").value(FORTINET_CODE))
                .andExpect(jsonPath("$.data.interestLinks[0].name").value("Fortinet"));
        // 모르는 기기는 빈 목록, 토큰 없음·형식 틀림은 거부, 없는 기록은 404
        mockMvc.perform(post(path, alert.notificationId()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pushToken\":\"ExponentPushToken[unknown]\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.interestLinks").isEmpty());
        mockMvc.perform(post(path, alert.notificationId()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(path, alert.notificationId() + 1000).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pushToken\":\"" + DEVICE_TOKEN + "\"}"))
                .andExpect(status().isNotFound());
        assertThat(jdbcTemplate.queryForObject("select count(*) from notification_feedback", Long.class)).isZero();
    }

    @Test
    void helpfulAndKnownReasonDoNotReachReviewQueue() throws Exception {
        NotifiedInterestAlert alert = dispatchFortinetInterestAlert();

        mockMvc.perform(post(FEEDBACK_PATH, alert.notificationId()).contentType(MediaType.APPLICATION_JSON)
                        .content(toFeedbackJson("HELPFUL", null, DEVICE_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reasonCode").doesNotExist());
        mockMvc.perform(post(FEEDBACK_PATH, alert.notificationId()).contentType(MediaType.APPLICATION_JSON)
                        .content(toFeedbackJson("NOT_RELEVANT", "TOO_FREQUENT", DEVICE_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.interestLinks[0].code").value(FORTINET_CODE));

        assertThat(jdbcTemplate.queryForObject("select count(*) from review_item where kind_code = ?", Long.class,
                AlertMismatchReviewKindHandler.KIND_CODE)).isZero();
    }

    @Test
    void rejectsUnknownReasonMissingNotificationAndNotice() throws Exception {
        NotifiedInterestAlert alert = dispatchFortinetInterestAlert();
        mockMvc.perform(post(FEEDBACK_PATH, alert.notificationId()).contentType(MediaType.APPLICATION_JSON)
                        .content(toFeedbackJson("NOT_RELEVANT", "NO_SUCH_REASON", DEVICE_TOKEN)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("NOTIFICATION_FEEDBACK_REASON_NOT_FOUND"));
        mockMvc.perform(post(FEEDBACK_PATH, 999_999_999L).contentType(MediaType.APPLICATION_JSON)
                        .content(toFeedbackJson("HELPFUL", null, null)))
                .andExpect(status().isNotFound());

        Long noticeId = jdbcTemplate.queryForObject("insert into notification (kind, title, body) values ('NOTICE', '공지', '본문') "
                + "returning id", Long.class);
        mockMvc.perform(post(FEEDBACK_PATH, noticeId).contentType(MediaType.APPLICATION_JSON)
                        .content(toFeedbackJson("HELPFUL", null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST"));
    }

    @Test
    void removesArticleTagOrMatchedAliasFromReviewQueue() throws Exception {
        // 첫 연결: 기사에서 태그만 빼기 (별칭은 그대로)
        NotifiedInterestAlert firstAlert = dispatchFortinetInterestAlert();
        submitMismatch(firstAlert, "NOT_USED");
        long firstItemId = findItemId("PRODUCT:" + FORTINET_CODE + ":article:" + firstAlert.articleId());
        reviewQueueService.process(firstItemId, AlertMismatchReviewKindHandler.REMOVE_ARTICLE_TAG_ACTION,
                ReviewActionInput.empty(), ADMIN_ACTOR);
        assertThat(articleRepository.findById(firstAlert.articleId()).orElseThrow().getClassificationState().getProductCode())
                .isNull();

        // 둘째 연결: 기사 분류 글에 든 가장 긴 별칭을 빼면 이 기사는 다시 분류 대기
        NotifiedInterestAlert secondAlert = dispatchFortinetInterestAlert();
        submitMismatch(secondAlert, "WRONG_PRODUCT");
        long secondItemId = findItemId("PRODUCT:" + FORTINET_CODE + ":article:" + secondAlert.articleId());
        reviewQueueService.process(secondItemId, AlertMismatchReviewKindHandler.REMOVE_ALIAS_ACTION,
                new ReviewActionInput(Map.of("alias", "forticlientems")), ADMIN_ACTOR);
        assertThat(jdbcTemplate.queryForObject("select match_terms from catalog_tag where kind = 'PRODUCT' and code = ?",
                String.class, FORTINET_CODE)).doesNotContain("forticlientems").contains("forticlient,");
        assertThat(articleRepository.findById(secondAlert.articleId()).orElseThrow().getClassificationState().getClassifiedAt())
                .isNull();
        assertThat(jdbcTemplate.queryForObject("select status from review_item where id = ?", String.class, secondItemId))
                .isEqualTo("RESOLVED");
    }

    private void submitMismatch(NotifiedInterestAlert alert, String reasonCode) throws Exception {
        mockMvc.perform(post(FEEDBACK_PATH, alert.notificationId()).contentType(MediaType.APPLICATION_JSON)
                        .content(toFeedbackJson("NOT_RELEVANT", reasonCode, DEVICE_TOKEN)))
                .andExpect(status().isOk());
    }

    // Fortinet 관심 기기 1대 + Fortinet 기사 1건 > 관심 기술 바로 알림 (기기 전용 기록)
    private NotifiedInterestAlert dispatchFortinetInterestAlert() {
        pushDeviceService.register(new PushDeviceRegisterRequest(DEVICE_TOKEN, PushPlatform.ANDROID, Set.of(),
                new QuietHoursRequest(false, LocalTime.of(22, 0), LocalTime.of(8, 0), "Asia/Seoul"),
                new InterestsRequest(Set.of(FORTINET_CODE), Set.of(), Set.of()),
                new DigestSettingsRequest(AlertDeliveryMode.IMMEDIATE, LocalTime.MIDNIGHT)));
        Article article = saveJudgedArticle("FortiClientEMS: SQL injection in device inventory " + System.nanoTime());
        clearInvocations(pushSender);
        urgentAlertDispatchService.dispatchPendingAlerts();
        ArgumentCaptor<List<PushMessage>> sentMessages = ArgumentCaptor.captor();
        verify(pushSender).send(sentMessages.capture());
        PushMessage pushMessage = sentMessages.getValue().get(0);
        long notificationId = Long.parseLong(pushMessage.data().get("notificationId"));
        assertThat(jdbcTemplate.queryForObject("select alert_category from notification_article where notification_id = ?",
                String.class, notificationId)).isEqualTo(AlertCategory.INTEREST.name());
        return new NotifiedInterestAlert(notificationId, article.getId());
    }

    private Article saveJudgedArticle(String title) {
        Instant now = Instant.now();
        Article article = Article.create(sourceRepository.findByCode(SourceCode.GHSA_HIGH).orElseThrow(),
                new ArticleDraft(ArticleKind.VULNERABILITY, ArticleRegion.OVERSEAS, title, "https://example.test/" + System.nanoTime(),
                        "GitHub", now, false, null, new BigDecimal("8.1"), "3.1", false, false, null, null, List.of()), now);
        article.applyAiAnalysis("VULNERABILITY", null, ArticleImportance.ROUTINE, null);
        articleClassificationService.classify(article);
        return articleRepository.save(article);
    }

    private long findEvidenceCount(String targetKey) {
        return jdbcTemplate.queryForObject("select evidence_count from review_item where kind_code = ? and target_key = ?",
                Long.class, AlertMismatchReviewKindHandler.KIND_CODE, targetKey);
    }

    private long findItemId(String targetKey) {
        return jdbcTemplate.queryForObject("select id from review_item where kind_code = ? and target_key = ?", Long.class,
                AlertMismatchReviewKindHandler.KIND_CODE, targetKey);
    }

    private static String toFeedbackJson(String kind, String reasonCode, String pushToken) {
        return "{\"kind\":\"" + kind + "\""
                + (reasonCode == null ? "" : ",\"reasonCode\":\"" + reasonCode + "\"")
                + (pushToken == null ? "" : ",\"pushToken\":\"" + pushToken + "\"") + "}";
    }

    private record NotifiedInterestAlert(long notificationId, long articleId) {
    }
}
