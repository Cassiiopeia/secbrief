package kr.suhsaechan.secbrief.web.account;

import kr.suhsaechan.secbrief.web.auth.KakaoMember;
import java.util.concurrent.Callable;
import java.util.ArrayList;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import kr.suhsaechan.secbrief.common.crypto.RandomSecret;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.CompletableFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.account.AccountDeletionService;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageFlushService;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditLogRepository;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.account.KakaoSignInNonceRepository;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.PushPlatform;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import kr.suhsaechan.secbrief.web.auth.FirebaseAdminGateway;
import kr.suhsaechan.secbrief.web.auth.FirebaseAuthConfig;
import kr.suhsaechan.secbrief.web.support.AdminTestAccounts;
import kr.suhsaechan.secbrief.web.support.ArticleTestWriter;
import kr.suhsaechan.secbrief.web.support.ContractShapes;
import kr.suhsaechan.secbrief.web.support.FirebaseTestTokens;
import kr.suhsaechan.secbrief.web.support.KakaoTestTokens;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * 리텐션·계정 흐름 (DB, #127): 앱 열림·사용 이벤트 > 기사 묶음 > 좋아요(로그인·멱등·속도 제한) > 공급자 목록(설정) > 카카오 토큰 교환
 * > 로그인과 기기 값 옮기기 > /me 상태·저장·읽음·관심 기술 > 기기 연결·로그아웃 > 계정 삭제·후처리·장기 미사용 > 관리자 화면·삭제(감사 기록)
 * 토큰은 테스트 RSA 키로 서명 (공개키 출처 빈을 테스트 키로 바꿈), 응답 모양은 계약 예시(contract/*.json)와 같은지
 */
@SpringBootTest(properties = "secbrief.auth.kakao.native-app-key=" + KakaoTestTokens.APP_KEY)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RetentionAccountFlowTest extends PostgresContainerTestSupport {

    private static final String ADMIN_USERNAME = AdminTestAccounts.randomUsername();

    @TestBean(name = FirebaseAuthConfig.FIREBASE_JWK_SOURCE_BEAN, methodName = "testJwkSource")
    private JWKSource<SecurityContext> firebaseJwkSource;

    @TestBean(name = FirebaseAuthConfig.KAKAO_JWK_SOURCE_BEAN, methodName = "testKakaoJwkSource")
    private JWKSource<SecurityContext> kakaoJwkSource;
    // 서비스 계정 대신 (Firebase 로 나가는 통신 없음)
    @MockitoBean
    private FirebaseAdminGateway firebaseAdminGateway;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private PushDeviceRepository pushDeviceRepository;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private AccountDeletionService accountDeletionService;
    @Autowired
    private SystemConfigService systemConfigService;
    @Autowired
    private ApiUsageFlushService apiUsageFlushService;
    @Autowired
    private AdminAuditLogRepository adminAuditLogRepository;

    @Autowired
    private KakaoSignInNonceRepository kakaoSignInNonceRepository;
    @Autowired
    private DataSource dataSource;

    private static final String KAKAO_EXCHANGE_PATH = "/api/v1/auth/kakao/firebase-token";

    private Article firstArticle;
    private Article secondArticle;

    static JWKSource<SecurityContext> testJwkSource() {
        return FirebaseTestTokens.jwkSource();
    }

    static JWKSource<SecurityContext> testKakaoJwkSource() {
        return KakaoTestTokens.jwkSource();
    }

    @BeforeEach
    void saveArticlesAndClearAccounts() {
        when(firebaseAdminGateway.isConfigured()).thenReturn(true);
        jdbcTemplate.update("delete from provider_cleanup_failure");
        jdbcTemplate.update("delete from account");
        jdbcTemplate.update("delete from article_like");
        jdbcTemplate.update("delete from app_open_daily");
        jdbcTemplate.update("delete from api_usage_daily");
        pushDeviceRepository.deleteAll();
        ArticleTestWriter articleTestWriter = new ArticleTestWriter(articleRepository, sourceRepository);
        firstArticle = articleTestWriter.saveArticle(Instant.now(), ArticleKind.VULNERABILITY, ArticleRegion.OVERSEAS,
                "VULNERABILITY", true);
        secondArticle = articleTestWriter.saveArticle(Instant.now(), ArticleKind.NEWS, ArticleRegion.DOMESTIC, "GENERAL", false);
    }

    @AfterEach
    void restoreLoginSettings() {
        systemConfigService.resetToDefault(ConfigKey.AUTH_APPLE_ON_ANDROID_ENABLED, "test", "restore");
        systemConfigService.resetToDefault(ConfigKey.AUTH_KAKAO_ENABLED, "test", "restore");
        systemConfigService.resetToDefault(ConfigKey.ACCOUNT_FEATURES_ENABLED, "test", "restore");
    }

    @Test
    void countsAppOpensAndUsageEventsWithoutIdentifiers() throws Exception {
        // 앞 테스트가 메모리에 남긴 건수 비우기
        apiUsageFlushService.flush();
        jdbcTemplate.update("delete from api_usage_daily");
        String today = LocalDate.now(java.time.ZoneId.of("Asia/Seoul")).toString();
        postJson("/api/v1/app-opens", "{\"firstOpenedOn\":\"" + today + "\",\"platform\":\"IOS\"}").andExpect(status().isNoContent());
        postJson("/api/v1/app-opens", "{\"firstOpenedOn\":\"" + today + "\",\"platform\":\"IOS\"}").andExpect(status().isNoContent());
        // 미래·옛 날짜·모르는 플랫폼은 세지 않고 204
        postJson("/api/v1/app-opens", "{\"firstOpenedOn\":\"2999-01-01\",\"platform\":\"IOS\"}").andExpect(status().isNoContent());
        postJson("/api/v1/app-opens", "{\"firstOpenedOn\":\"2019-01-01\",\"platform\":\"IOS\"}").andExpect(status().isNoContent());
        postJson("/api/v1/app-opens", "{\"firstOpenedOn\":\"" + today + "\",\"platform\":\"TV\"}").andExpect(status().isNoContent());
        postJson("/api/v1/usage-events", "{\"type\":\"ARTICLE_SAVE\"}").andExpect(status().isNoContent());
        postJson("/api/v1/usage-events", "{\"type\":\"PUSH_ACCEPTED\"}").andExpect(status().isNoContent());
        postJson("/api/v1/usage-events", "{\"type\":\"UNKNOWN\"}").andExpect(status().isNoContent());
        apiUsageFlushService.flush();

        assertThat(jdbcTemplate.queryForList("select open_count from app_open_daily", Long.class)).containsExactly(2L);
        assertThat(jdbcTemplate.queryForList("select usage_group from api_usage_daily", String.class))
                .containsExactly("ARTICLE_SAVE");
    }

    @Test
    void returnsArticleCardsInRequestOrderWithoutMissingOrWithdrawn() throws Exception {
        Article withdrawnArticle = new ArticleTestWriter(articleRepository, sourceRepository)
                .saveArticle(Instant.now(), ArticleKind.NEWS, ArticleRegion.DOMESTIC, "GENERAL", false);
        jdbcTemplate.update("update article set withdrawn_at = now() where id = ?", withdrawnArticle.getId());

        JsonNode data = readData(mockMvc.perform(get("/api/v1/articles/by-ids").param("ids",
                secondArticle.getId() + "," + withdrawnArticle.getId() + ",999999999," + firstArticle.getId())));

        assertThat(data.path("articles").findValuesAsText("id"))
                .containsExactly(secondArticle.getId().toString(), firstArticle.getId().toString());
        ContractShapes.assertSameShape(data, readContract("articles-by-ids.json"));
    }

    @Test
    void likesNeedSignInAreIdempotentCountedOnDetailAndRateLimited() throws Exception {
        String likePath = "/api/v1/articles/" + firstArticle.getId() + "/like";
        String uid = signInNewAccount();
        mockMvc.perform(put(likePath)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("AUTH_TOKEN_MISSING"));

        JsonNode liked = readData(withToken(put(likePath), uid, "google.com"));
        withToken(put(likePath), uid, "google.com").andExpect(jsonPath("$.data.likeCount").value(1));
        withToken(put(likePath), signInNewAccount(), "google.com").andExpect(jsonPath("$.data.likeCount").value(2));
        ContractShapes.assertSameShape(liked, readContract("article-like.json"));
        assertThat(liked.path("isLiked").asBoolean()).isTrue();
        mockMvc.perform(get("/api/v1/articles/" + firstArticle.getId())).andExpect(jsonPath("$.data.likeCount").value(2));

        withToken(delete(likePath), uid, "google.com")
                .andExpect(jsonPath("$.data.isLiked").value(false)).andExpect(jsonPath("$.data.likeCount").value(1));
        withToken(put("/api/v1/articles/999999999/like"), uid, "google.com").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("ARTICLE_NOT_FOUND"));

        // 계정당 1분 20번
        String limitedUid = signInNewAccount();
        for (int pressCount = 0; pressCount < 20; pressCount++) {
            withToken(put(likePath), limitedUid, "google.com").andExpect(status().isOk());
        }
        withToken(put(likePath), limitedUid, "google.com").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.errorCode").value("REACTION_RATE_LIMITED"));
    }

    @Test
    void listsProvidersByPlatformSettingsAndKakaoReadiness() throws Exception {
        // 카카오 설정(서비스 계정)이 없으면 숨김, 계정 기능은 기본 꺼짐
        mockMvc.perform(get("/api/v1/auth/providers").param("platform", "IOS"))
                .andExpect(content().json("{\"data\":{\"providers\":[\"APPLE\",\"GOOGLE\"],\"isAccountFeatureEnabled\":false}}"));

        when(firebaseAdminGateway.isKakaoLoginConfigured()).thenReturn(true);
        systemConfigService.update(ConfigKey.ACCOUNT_FEATURES_ENABLED, "true", "test", "open");
        JsonNode iosProviders = readData(mockMvc.perform(get("/api/v1/auth/providers").param("platform", "IOS")));
        ContractShapes.assertSameShape(iosProviders, readContract("auth-providers.json"));
        assertThat(iosProviders.path("providers").toString()).isEqualTo("[\"KAKAO\",\"APPLE\",\"GOOGLE\"]");
        assertThat(iosProviders.path("isAccountFeatureEnabled").asBoolean()).isTrue();
        mockMvc.perform(get("/api/v1/auth/providers").param("platform", "ANDROID"))
                .andExpect(content().json("{\"data\":{\"providers\":[\"KAKAO\",\"GOOGLE\"]}}"));

        systemConfigService.update(ConfigKey.AUTH_APPLE_ON_ANDROID_ENABLED, "true", "test", "apple on android");
        systemConfigService.update(ConfigKey.AUTH_KAKAO_ENABLED, "false", "test", "kakao off");

        mockMvc.perform(get("/api/v1/auth/providers").param("platform", "ANDROID"))
                .andExpect(content().json("{\"data\":{\"providers\":[\"APPLE\",\"GOOGLE\"]}}"));
    }

    @Test
    void exchangesKakaoIdTokenOnceWithServerIssuedNonce() throws Exception {
        String noncePath = "/api/v1/auth/kakao/nonce";
        mockMvc.perform(post(noncePath)).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value("AUTH_PROVIDER_DISABLED"));
        when(firebaseAdminGateway.isKakaoLoginConfigured()).thenReturn(true);
        when(firebaseAdminGateway.createKakaoCustomToken(new KakaoMember("12345", null))).thenReturn("firebase-custom-token");

        JsonNode issued = readData(mockMvc.perform(post(noncePath)));
        ContractShapes.assertSameShape(issued, readContract("auth-kakao-nonce.json"));
        String nonce = issued.path("nonce").asText();
        String body = kakaoExchangeBody(nonce);
        JsonNode exchanged = readData(postJson(KAKAO_EXCHANGE_PATH, body));
        ContractShapes.assertSameShape(exchanged, readContract("auth-kakao-firebase-token.json"));
        assertThat(exchanged.path("customToken").asText()).isEqualTo("firebase-custom-token");

        // 같은 토큰 다시: nonce 소비됨
        expectKakaoTokenRejected(body);
        // nonce 가 되살아나도 교환한 토큰은 거부
        kakaoSignInNonceRepository.save(toSha256(nonce), Instant.now().plusSeconds(60));
        expectKakaoTokenRejected(body);
        // 서버가 발급하지 않은 nonce, 만료된 nonce
        expectKakaoTokenRejected(kakaoExchangeBody("app-made-nonce"));
        String expiredNonce = readData(mockMvc.perform(post(noncePath))).path("nonce").asText();
        jdbcTemplate.update("update kakao_sign_in_nonce set expires_at = now() - interval '1 second'");
        expectKakaoTokenRejected(kakaoExchangeBody(expiredNonce));
        expectKakaoTokenRejected("{\"idToken\":\"nope\",\"rawNonce\":\"x\"}");
    }

    @Test
    void doesNotTakeOverPushDeviceLinkedToAnotherAccount() throws Exception {
        String ownerUid = signInNewAccount();
        long ownerId = accountRepository.findByFirebaseUid(ownerUid).orElseThrow().getId();
        String pushToken = "ExponentPushToken[owned-" + UUID.randomUUID() + "]";
        PushDevice ownedDevice = PushDevice.create(pushToken, PushPlatform.IOS, EnumSet.of(AlertCategory.KEV));
        ownedDevice.linkAccount(ownerId);
        pushDeviceRepository.save(ownedDevice);

        // 다른 계정이 토큰만 알고 로그인: 연결 그대로
        String otherUid = "uid-" + UUID.randomUUID();
        withToken(post("/api/v1/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                .content("{\"platform\":\"IOS\",\"pushToken\":\"" + pushToken + "\"}"), otherUid, "google.com")
                .andExpect(status().isOk());
        assertThat(pushDeviceRepository.findByPushToken(pushToken).orElseThrow().getAccountId()).isEqualTo(ownerId);

        // 단건 켜기 응답에 남의 기기 설정이 담기지 않음
        String toggle = "{\"kind\":\"FIELD\",\"code\":\"network\",\"isSubscribed\":true,\"pushToken\":\"" + pushToken + "\"}";
        withToken(put("/api/v1/me/interests/toggle").contentType(MediaType.APPLICATION_JSON).content(toggle), otherUid, "google.com")
                .andExpect(jsonPath("$.data.enabledAlertCategories").isEmpty());
        withToken(put("/api/v1/me/interests/toggle").contentType(MediaType.APPLICATION_JSON).content(toggle), ownerUid, "google.com")
                .andExpect(jsonPath("$.data.enabledAlertCategories[0]").value("KEV"));

        // 다른 계정 로그인 상태의 기기 등록은 거절, 연결 그대로
        String registration = "{\"pushToken\":\"" + pushToken + "\",\"platform\":\"IOS\",\"enabledAlertCategories\":[\"KEV\"]}";
        withToken(put("/api/v1/push-devices").contentType(MediaType.APPLICATION_JSON).content(registration), otherUid, "google.com")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("PUSH_DEVICE_LINKED_TO_OTHER_ACCOUNT"));
        assertThat(pushDeviceRepository.findByPushToken(pushToken).orElseThrow().getAccountId()).isEqualTo(ownerId);

        // 이전 계정이 삭제되면 DB 가 연결을 비움(on delete set null) > 새 계정 등록 가능
        jdbcTemplate.update("delete from account where id = ?", ownerId);
        withToken(put("/api/v1/push-devices").contentType(MediaType.APPLICATION_JSON).content(registration), otherUid, "google.com")
                .andExpect(status().isOk());
        assertThat(pushDeviceRepository.findByPushToken(pushToken).orElseThrow().getAccountId())
                .isEqualTo(accountRepository.findByFirebaseUid(otherUid).orElseThrow().getId());
    }

    @Test
    void unlinksPushDeviceWithIssuedKeyWithoutSignIn() throws Exception {
        String uid = signInNewAccount();
        String pushToken = "ExponentPushToken[unlink-" + UUID.randomUUID() + "]";
        withToken(put("/api/v1/me/interests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"productCodes\":[\"fortinet\"],\"fieldCodes\":[],\"ecosystemCodes\":[]}"), uid, "google.com");
        String registration = "{\"pushToken\":\"" + pushToken + "\",\"platform\":\"IOS\",\"enabledAlertCategories\":[\"KEV\"]}";
        // 비로그인 등록에는 해제 키가 없고, 로그인 등록에는 새 키 (서버에는 해시만)
        putJson("/api/v1/push-devices", registration).andExpect(jsonPath("$.data.unlinkKey").doesNotExist());
        String unlinkKey = readData(withToken(put("/api/v1/push-devices").contentType(MediaType.APPLICATION_JSON)
                .content(registration), uid, "google.com")).path("unlinkKey").asText();
        assertThat(unlinkKey).isNotBlank();
        assertThat(jdbcTemplate.queryForObject("select unlink_key_hash from push_device where push_token = ?", String.class, pushToken))
                .isNotEqualTo(unlinkKey).hasSize(64);

        // 틀린 키도 같은 응답, 연결은 그대로
        postJson("/api/v1/push-devices/unlink", unlinkBody(pushToken, "wrong-key")).andExpect(status().isNoContent());
        assertThat(pushDeviceRepository.findByPushToken(pushToken).orElseThrow().isLinkedToAccount()).isTrue();
        postJson("/api/v1/push-devices/unlink", unlinkBody(pushToken, unlinkKey)).andExpect(status().isNoContent());

        PushDevice unlinkedDevice = pushDeviceRepository.findByPushToken(pushToken).orElseThrow();
        assertThat(unlinkedDevice.isLinkedToAccount()).isFalse();
        assertThat(unlinkedDevice.getUnlinkKeyHash()).isNull();
        assertThat(jdbcTemplate.queryForList("select code from push_device_interest i join push_device d on d.id = i.push_device_id"
                + " where d.push_token = ?", String.class, pushToken)).containsExactly("fortinet");
        // 풀린 기기·없는 기기는 성공, 새 계정이 이어 씀
        postJson("/api/v1/push-devices/unlink", unlinkBody(pushToken, unlinkKey)).andExpect(status().isNoContent());
        withToken(put("/api/v1/push-devices").contentType(MediaType.APPLICATION_JSON).content(registration),
                signInNewAccount(), "google.com").andExpect(status().isOk());
    }

    @Test
    void ignoresWritesToLinkedDeviceWithoutSignIn() throws Exception {
        String uid = signInNewAccount();
        String pushToken = "ExponentPushToken[readonly-" + UUID.randomUUID() + "]";
        String registration = "{\"pushToken\":\"" + pushToken + "\",\"platform\":\"IOS\",\"enabledAlertCategories\":[\"KEV\"]}";
        // 연결 전(이전 앱 모양의 요청)은 지금처럼 바꾸고 지움
        putJson("/api/v1/push-devices", registration).andExpect(status().isOk());
        putJson("/api/v1/push-devices", registration.replace("[\"KEV\"]", "[]")).andExpect(status().isOk());
        assertThat(pushDeviceRepository.findByPushToken(pushToken)).isEmpty();
        withToken(put("/api/v1/push-devices").contentType(MediaType.APPLICATION_JSON).content(registration), uid, "google.com")
                .andExpect(status().isOk());
        String savedState = readLinkedDeviceState(pushToken);

        // 비로그인: 설정 교체·삭제·관심 켜기·논문 설정 모두 읽기만
        putJson("/api/v1/push-devices", registration.replace("[\"KEV\"]",
                "[],\"quietHours\":{\"isEnabled\":true,\"startTime\":\"01:00\",\"endTime\":\"02:00\",\"timeZone\":\"Asia/Seoul\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabledAlertCategories[0]").value("KEV"))
                .andExpect(jsonPath("$.data.quietHours.isEnabled").value(false))
                .andExpect(jsonPath("$.data.interests").doesNotExist());
        putJson("/api/v1/push-devices/interest", "{\"pushToken\":\"" + pushToken
                + "\",\"platform\":\"IOS\",\"kind\":\"PRODUCT\",\"code\":\"fortinet\",\"isSubscribed\":true}")
                .andExpect(status().isOk());
        putJson("/api/v1/push-devices/paper-digest", "{\"pushToken\":\"" + pushToken
                + "\",\"platform\":\"IOS\",\"cadence\":\"OFF\"}").andExpect(status().isOk());
        assertThat(readLinkedDeviceState(pushToken)).isEqualTo(savedState);

        // 다른 계정의 로그인 요청은 409, 연결한 계정의 논문 설정 끄기는 행을 남김
        String paperOff = "{\"pushToken\":\"" + pushToken + "\",\"platform\":\"IOS\",\"cadence\":\"OFF\"}";
        withToken(put("/api/v1/push-devices/paper-digest").contentType(MediaType.APPLICATION_JSON).content(paperOff),
                signInNewAccount(), "google.com").andExpect(status().isConflict());
        withToken(put("/api/v1/push-devices/paper-digest").contentType(MediaType.APPLICATION_JSON).content(paperOff),
                uid, "google.com").andExpect(status().isOk());
        assertThat(pushDeviceRepository.findByPushToken(pushToken)).isPresent();
    }

    // 연결 기기와 계정의 저장값 요약 (바뀌지 않았는지 비교)
    private String readLinkedDeviceState(String pushToken) {
        return jdbcTemplate.queryForList("select d.account_id, d.updated_at, d.is_quiet_hours_enabled,"
                + " (select count(*) from push_device_alert_category c where c.push_device_id = d.id) as categories,"
                + " (select count(*) from account_interest i where i.account_id = d.account_id) as interests"
                + " from push_device d where d.push_token = ?", pushToken).toString();
    }

    @Test
    void unlinkWaitsForConcurrentRelink() throws Exception {
        String uid = signInNewAccount();
        String pushToken = "ExponentPushToken[race-" + UUID.randomUUID() + "]";
        String registration = "{\"pushToken\":\"" + pushToken + "\",\"platform\":\"IOS\",\"enabledAlertCategories\":[\"KEV\"]}";
        String oldUnlinkKey = readData(withToken(put("/api/v1/push-devices").contentType(MediaType.APPLICATION_JSON)
                .content(registration), uid, "google.com")).path("unlinkKey").asText();
        CompletableFuture<Void> concurrentUnlink = new CompletableFuture<>();
        new TransactionTemplate(transactionManager).executeWithoutResult(transaction -> {
            // 다시 연결(새 키)이 행을 잠근 동안 옛 키의 해제가 들어옴
            PushDevice lockedDevice = pushDeviceRepository.findForUpdateByPushToken(pushToken).orElseThrow();
            Thread.ofPlatform().start(() -> {
                try {
                    postJson("/api/v1/push-devices/unlink", unlinkBody(pushToken, oldUnlinkKey)).andExpect(status().isNoContent());
                    concurrentUnlink.complete(null);
                } catch (Throwable error) {
                    concurrentUnlink.completeExceptionally(error);
                }
            });
            assertThatThrownBy(() -> concurrentUnlink.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
            lockedDevice.replaceUnlinkKeyHash(RandomSecret.toSha256Hex("new-key"));
        });
        concurrentUnlink.get(10, TimeUnit.SECONDS);
        assertThat(pushDeviceRepository.findByPushToken(pushToken).orElseThrow().isLinkedToAccount()).isTrue();
    }

    private static String unlinkBody(String pushToken, String unlinkKey) {
        return "{\"pushToken\":\"" + pushToken + "\",\"unlinkKey\":\"" + unlinkKey + "\"}";
    }

    @Test
    void keepsAccountSeenWhileInactiveDeletionIsRunning() throws Exception {
        String uid = signInNewAccount();
        jdbcTemplate.update("update account set last_seen_at = now() - interval '3 years' where firebase_uid = ?", uid);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try (Connection appOpen = dataSource.getConnection()) {
            appOpen.setAutoCommit(false);
            try (Statement statement = appOpen.createStatement()) {
                statement.executeUpdate("update account set last_seen_at = now() where firebase_uid = '" + uid + "'");
            }
            Future<Integer> deletedCount = executor.submit(() -> accountDeletionService.deleteInactiveAccounts());
            // 삭제가 행 잠금을 기다리는 동안 접속 갱신 커밋
            Thread.sleep(500);
            appOpen.commit();
            assertThat(deletedCount.get(10, TimeUnit.SECONDS)).isZero();
        } finally {
            executor.shutdownNow();
        }
        assertThat(accountRepository.findByFirebaseUid(uid)).isPresent();
    }

    @Test
    void deletesInactiveAccountsInBatches() {
        // 한 묶음(500)보다 1개 많게
        jdbcTemplate.update("""
                insert into account (firebase_uid, provider, last_seen_at)
                select 'bulk-' || n, 'GOOGLE', now() - interval '3 years' from generate_series(1, 501) as n
                """);

        assertThat(accountDeletionService.deleteInactiveAccounts()).isEqualTo(501);

        assertThat(accountRepository.count()).isZero();
    }

    @Test
    void skipsInactiveDeletionWhileAnotherServerHoldsTheLock() throws Exception {
        String uid = signInNewAccount();
        jdbcTemplate.update("update account set last_seen_at = now() - interval '3 years' where firebase_uid = ?", uid);
        try (Connection otherServer = dataSource.getConnection()) {
            otherServer.setAutoCommit(false);
            try (Statement statement = otherServer.createStatement()) {
                statement.execute("select pg_advisory_xact_lock(127000001)");
            }
            assertThat(accountDeletionService.deleteInactiveAccounts()).isZero();
            otherServer.rollback();
        }
        assertThat(accountDeletionService.deleteInactiveAccounts()).isEqualTo(1);
    }

    @Test
    void rejectsMissingAndInvalidTokens() throws Exception {
        mockMvc.perform(get("/api/v1/me/state")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("AUTH_TOKEN_MISSING"));
        mockMvc.perform(get("/api/v1/me/state").header(HttpHeaders.AUTHORIZATION, "Bearer nope"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.errorCode").value("AUTH_TOKEN_INVALID"));
        mockMvc.perform(get("/api/v1/me/state").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + FirebaseTestTokens.createToken("uid-password", "password", Instant.now())))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("AUTH_PROVIDER_NOT_SUPPORTED"));
        // 계정 없는 uid
        withToken(get("/api/v1/me/state"), "uid-without-account", "google.com").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("ACCOUNT_NOT_FOUND"));
    }

    @Test
    void signInMergesDeviceStateAndLinksPushDevice() throws Exception {
        String uid = "uid-" + UUID.randomUUID();
        String pushToken = "ExponentPushToken[account-" + UUID.randomUUID() + "]";
        pushDeviceRepository.save(PushDevice.create(pushToken, PushPlatform.IOS, EnumSet.of(AlertCategory.KEV)));

        // 첫 기기: 새 계정 (모르는 code·없는 기사는 빠짐)
        JsonNode firstSignIn = readData(withToken(post("/api/v1/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                .content(signInBody(pushToken, "[\"fortinet\",\"not-in-catalog\"]", "IMMEDIATE", "07:30",
                        "[{\"articleId\":" + firstArticle.getId() + ",\"savedAt\":\"2026-11-30T01:00:00Z\"},{\"articleId\":999999999}]",
                        "[" + firstArticle.getId() + "]")), uid, "google.com"));

        ContractShapes.assertSameShape(firstSignIn, readContract("auth-sign-in.json"));
        assertThat(firstSignIn.path("account").path("isNewAccount").asBoolean()).isTrue();
        assertThat(firstSignIn.path("account").path("provider").asText()).isEqualTo("GOOGLE");
        assertThat(firstSignIn.at("/mergedState/interests/productCodes").toString()).isEqualTo("[\"fortinet\"]");
        assertThat(firstSignIn.at("/mergedState/digest/deliveryMode").asText()).isEqualTo("IMMEDIATE");
        assertThat(firstSignIn.at("/mergedState/savedArticles").size()).isEqualTo(1);
        assertThat(firstSignIn.at("/mergedState/savedArticles/0/savedAt").asText()).isEqualTo("2026-11-30T01:00:00Z");
        long accountId = firstSignIn.path("account").path("id").asLong();
        assertThat(pushDeviceRepository.findByPushToken(pushToken).orElseThrow().getAccountId()).isEqualTo(accountId);
        // 이메일 클레임은 저장하지 않음
        assertThat(jdbcTemplate.queryForObject("select count(*) from account where firebase_uid = ?", Long.class, uid)).isEqualTo(1L);

        // 둘째 기기: 쓰던 계정 (관심 기술·저장·읽음 합집합, 받는 방식은 계정 값)
        JsonNode secondSignIn = readData(withToken(post("/api/v1/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                .content(signInBody(null, "[]", "DIGEST", "09:00",
                        "[{\"articleId\":" + secondArticle.getId() + ",\"savedAt\":\"2026-12-01T01:00:00Z\"}]",
                        "[" + secondArticle.getId() + "]")), uid, "apple.com"));
        assertThat(secondSignIn.path("account").path("isNewAccount").asBoolean()).isFalse();
        assertThat(secondSignIn.path("account").path("provider").asText()).isEqualTo("APPLE");
        assertThat(secondSignIn.at("/mergedState/interests/productCodes").toString()).isEqualTo("[\"fortinet\"]");
        assertThat(secondSignIn.at("/mergedState/digest/deliveryMode").asText()).isEqualTo("IMMEDIATE");
        assertThat(secondSignIn.at("/mergedState/savedArticles").findValuesAsText("articleId"))
                .containsExactly(secondArticle.getId().toString(), firstArticle.getId().toString());
        assertThat(secondSignIn.at("/mergedState/readArticleIds").toString())
                .isEqualTo("[" + secondArticle.getId() + "," + firstArticle.getId() + "]");
        apiUsageFlushService.flush();
        assertThat(jdbcTemplate.queryForList("select usage_group from api_usage_daily order by usage_group", String.class))
                .contains("ACCOUNT_SIGN_IN", "ACCOUNT_SIGN_UP");
    }

    @Test
    void signInWithoutDeviceStateAsksOnceAndMergeOrDeclineAnswers() throws Exception {
        String uid = "uid-" + UUID.randomUUID();
        String signInOnly = "{\"platform\":\"IOS\"}";
        JsonNode firstSignIn = readData(withToken(post("/api/v1/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                .content(signInOnly), uid, "google.com"));
        assertThat(firstSignIn.path("account").path("isDeviceStateMergeAnswered").asBoolean()).isFalse();

        // 옮기기: 빈 계정이라 받는 방식은 기기 값
        withToken(post("/api/v1/me/device-state-merge").contentType(MediaType.APPLICATION_JSON).content("""
                {"interests":{"productCodes":["fortinet"],"fieldCodes":[],"ecosystemCodes":[]},
                 "digest":{"deliveryMode":"IMMEDIATE","digestTime":"07:30"},"savedArticles":[],"readArticleIds":[]}
                """), uid, "google.com")
                .andExpect(jsonPath("$.data.interests.productCodes[0]").value("fortinet"))
                .andExpect(jsonPath("$.data.digest.deliveryMode").value("IMMEDIATE"));
        assertThat(readData(withToken(post("/api/v1/auth/sign-in").contentType(MediaType.APPLICATION_JSON).content(signInOnly),
                uid, "google.com")).path("account").path("isDeviceStateMergeAnswered").asBoolean()).isTrue();

        // 옮기지 않기: 본문 없이 응답만 표시
        String declinedUid = "uid-" + UUID.randomUUID();
        withToken(post("/api/v1/auth/sign-in").contentType(MediaType.APPLICATION_JSON).content(signInOnly), declinedUid, "google.com");
        withToken(post("/api/v1/me/device-state-merge"), declinedUid, "google.com")
                .andExpect(jsonPath("$.data.interests.productCodes").isEmpty());
        assertThat(accountRepository.findByFirebaseUid(declinedUid).orElseThrow().isDeviceStateMergeAnswered()).isTrue();
    }

    @Test
    void meEndpointsKeepStateOnAccount() throws Exception {
        String uid = signInNewAccount();

        // 저장: 멱등, 목록 카드, 풀기, 300개 한도, 없는 기사
        JsonNode saved = readData(withToken(put("/api/v1/me/saved-articles/" + firstArticle.getId()), uid, "google.com"));
        withToken(put("/api/v1/me/saved-articles/" + firstArticle.getId()), uid, "google.com")
                .andExpect(jsonPath("$.data.savedAt").value(saved.path("savedAt").asText()));
        JsonNode savedList = readData(withToken(get("/api/v1/me/saved-articles"), uid, "google.com"));
        ContractShapes.assertSameShape(savedList, readContract("me-saved-articles.json"));
        withToken(delete("/api/v1/me/saved-articles/" + firstArticle.getId()), uid, "google.com").andExpect(status().isNoContent());
        withToken(put("/api/v1/me/saved-articles/999999999"), uid, "google.com").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("ARTICLE_NOT_FOUND"));
        long accountId = accountRepository.findByFirebaseUid(uid).orElseThrow().getId();
        jdbcTemplate.update("""
                insert into account_saved_article (account_id, article_id, saved_at)
                select ?, id, now() from article order by id limit 300
                """, accountId);
        long savedCount = jdbcTemplate.queryForObject("select count(*) from account_saved_article where account_id = ?",
                Long.class, accountId);
        if (savedCount >= 300) {
            Article extraArticle = new ArticleTestWriter(articleRepository, sourceRepository)
                    .saveArticle(Instant.now(), ArticleKind.NEWS, ArticleRegion.DOMESTIC, "GENERAL", false);
            withToken(put("/api/v1/me/saved-articles/" + extraArticle.getId()), uid, "google.com").andExpect(status().isConflict())
                    .andExpect(jsonPath("$.errorCode").value("SAVED_ARTICLE_LIMIT_EXCEEDED"));
        }
        jdbcTemplate.update("delete from account_saved_article where account_id = ?", accountId);

        // 읽음 더하기, 관심 기술·단건·받는 방식
        withToken(post("/api/v1/me/read-articles").contentType(MediaType.APPLICATION_JSON)
                .content("{\"articleIds\":[" + secondArticle.getId() + "]}"), uid, "google.com").andExpect(status().isNoContent());
        withToken(put("/api/v1/me/interests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"productCodes\":[\"fortinet\",\"not-in-catalog\"],\"fieldCodes\":[],\"ecosystemCodes\":[\"pypi\"]}"),
                uid, "google.com").andExpect(content().json("{\"data\":{\"productCodes\":[\"fortinet\"],\"ecosystemCodes\":[\"pypi\"]}}"));
        withToken(put("/api/v1/me/interests/toggle").contentType(MediaType.APPLICATION_JSON)
                .content("{\"kind\":\"FIELD\",\"code\":\"network\",\"isSubscribed\":true}"), uid, "google.com")
                .andExpect(jsonPath("$.data.interests.fieldCodes[0]").value("network"))
                .andExpect(jsonPath("$.data.enabledAlertCategories").isEmpty());
        withToken(put("/api/v1/me/interests/toggle").contentType(MediaType.APPLICATION_JSON)
                .content("{\"kind\":\"FIELD\",\"code\":\"not-in-catalog\",\"isSubscribed\":true}"), uid, "google.com")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value("INTEREST_TAG_NOT_FOUND"));
        withToken(put("/api/v1/me/digest").contentType(MediaType.APPLICATION_JSON)
                .content("{\"deliveryMode\":\"IMMEDIATE\",\"digestTime\":\"06:30\"}"), uid, "google.com")
                .andExpect(content().json("{\"data\":{\"deliveryMode\":\"IMMEDIATE\",\"digestTime\":\"06:30\"}}"));

        JsonNode state = readData(withToken(get("/api/v1/me/state"), uid, "google.com"));
        assertThat(state.path("readArticleIds").get(0).asLong()).isEqualTo(secondArticle.getId());
        assertThat(state.path("cancelledDeletionOn").isNull()).isTrue();

        // 23개월 넘게 안 쓴 계정: 이번 방문으로 취소된 정리 예정일(이전 접속 + 2년) 1번 안내, 마지막 접속은 갱신
        jdbcTemplate.update("update account set last_seen_at = now() - interval '2 years' + interval '10 days' where id = ?", accountId);
        JsonNode noticeState = readData(withToken(get("/api/v1/me/state"), uid, "google.com"));
        ContractShapes.assertSameShape(noticeState, readContract("me-state.json"));
        assertThat(noticeState.path("cancelledDeletionOn").asText())
                .isEqualTo(LocalDate.now(java.time.ZoneId.of("Asia/Seoul")).plusDays(10).toString());
        assertThat(jdbcTemplate.queryForObject("select last_seen_at > now() - interval '1 minute' from account where id = ?",
                Boolean.class, accountId)).isTrue();
        assertThat(readData(withToken(get("/api/v1/me/state"), uid, "google.com")).path("cancelledDeletionOn").isNull()).isTrue();
    }

    @Test
    void subscribesToCveChangesOnlyForKnownCvesWithLimitAndShape() throws Exception {
        String uid = signInNewAccount();
        ArticleTestWriter articleTestWriter = new ArticleTestWriter(articleRepository, sourceRepository);
        Article article = articleTestWriter.saveArticle(Instant.now(), ArticleKind.VULNERABILITY, ArticleRegion.OVERSEAS, "GENERAL", false);
        jdbcTemplate.update("update article set cve_id = 'CVE-2099-0327' where id = ?", article.getId());
        String subscribePath = "/api/v1/me/cve-subscriptions/cve-2099-0327";
        mockMvc.perform(put(subscribePath)).andExpect(status().isUnauthorized());

        // 소문자도 대문자로 정리, 두 번 눌러도 1건
        JsonNode subscription = readData(withToken(put(subscribePath), uid, "google.com"));
        withToken(put(subscribePath), uid, "google.com").andExpect(jsonPath("$.data.isSubscribed").value(true));
        ContractShapes.assertSameShape(subscription, readContract("me-cve-subscription.json"));
        assertThat(subscription.path("cveId").asText()).isEqualTo("CVE-2099-0327");

        // 모르는 CVE 404, 잘못된 번호 400
        withToken(put("/api/v1/me/cve-subscriptions/CVE-2099-9998"), uid, "google.com").andExpect(status().isNotFound());
        withToken(put("/api/v1/me/cve-subscriptions/not-a-cve"), uid, "google.com").andExpect(status().isBadRequest());

        JsonNode list = readData(withToken(get("/api/v1/me/cve-subscriptions"), uid, "google.com"));
        assertThat(list.path("items")).hasSize(1);
        assertThat(list.path("items").get(0).path("articleId").asLong()).isEqualTo(article.getId());
        jdbcTemplate.update("insert into article_change (article_id, change_kind, previous_value, current_value, source_code, "
                + "is_backfill, detected_at) values (?, 'CVSS_SCORE', '7.5', '9.8', 'NVD', false, now())", article.getId());
        ContractShapes.assertSameShape(readData(withToken(get("/api/v1/me/cve-subscriptions"), uid, "google.com")),
                readContract("me-cve-subscriptions.json"));

        withToken(delete(subscribePath), uid, "google.com").andExpect(jsonPath("$.data.isSubscribed").value(false));
        withToken(get("/api/v1/me/cve-subscriptions"), uid, "google.com").andExpect(jsonPath("$.data.items").isEmpty());
        // 변경 이력이 다른 테스트(관리자 빈 표 화면)에 남지 않게 (기사를 지우면 이력도 함께)
        jdbcTemplate.update("delete from article where id = ?", article.getId());
    }

    @Test
    void followsArticleAndCountsNewsOfSameCveOnce() throws Exception {
        String uid = signInNewAccount();
        ArticleTestWriter articleTestWriter = new ArticleTestWriter(articleRepository, sourceRepository);
        Article followed = articleTestWriter.saveArticle(Instant.now(), ArticleKind.NEWS, ArticleRegion.DOMESTIC, "GENERAL", false);
        String followPath = "/api/v1/me/followed-articles/" + followed.getId();
        mockMvc.perform(put(followPath)).andExpect(status().isUnauthorized());

        JsonNode follow = readData(withToken(put(followPath), uid, "google.com"));
        withToken(put(followPath), uid, "google.com").andExpect(jsonPath("$.data.isFollowing").value(true));
        ContractShapes.assertSameShape(follow, readContract("me-followed-article.json"));
        withToken(put("/api/v1/me/followed-articles/999999999"), uid, "google.com").andExpect(status().isNotFound());

        // 같은 CVE 의 새 기사 1건 > 새 소식 1, 목록을 열면 0
        Article later = articleTestWriter.saveArticle(Instant.now(), ArticleKind.NEWS, ArticleRegion.DOMESTIC, "GENERAL", false);
        jdbcTemplate.update("insert into article_cve (article_id, cve_id) values (?, 'CVE-2099-0001'), (?, 'CVE-2099-0001')",
                followed.getId(), later.getId());
        jdbcTemplate.update("update article set collected_at = now() + interval '1 minute' where id = ?", later.getId());
        assertThat(readData(withToken(get("/api/v1/me/state"), uid, "google.com")).path("counts").path("followedWithNews").asInt())
                .isEqualTo(1);
        JsonNode stories = readData(withToken(get("/api/v1/me/followed-stories"), uid, "google.com"));
        ContractShapes.assertSameShape(stories, readContract("me-followed-stories.json"));
        assertThat(stories.path("items").get(0).path("articleCount").asInt()).isEqualTo(2);
        assertThat(stories.path("items").get(0).path("newArticleCount").asInt()).isEqualTo(1);
        jdbcTemplate.update("update article set collected_at = now() - interval '1 minute' where id = ?", later.getId());
        withToken(get("/api/v1/me/followed-stories"), uid, "google.com")
                .andExpect(jsonPath("$.data.items[0].newArticleCount").value(0));

        // 상세 viewer: 로그아웃은 null
        mockMvc.perform(get("/api/v1/articles/" + followed.getId())).andExpect(jsonPath("$.data.viewer").isEmpty());
        withToken(get("/api/v1/articles/" + followed.getId()), uid, "google.com")
                .andExpect(jsonPath("$.data.viewer.isFollowing").value(true))
                .andExpect(jsonPath("$.data.viewer.isSaved").value(false));

        withToken(putJsonRequest("/api/v1/me/followed-story-alert", "{\"isEnabled\":false}"), uid, "google.com")
                .andExpect(jsonPath("$.data.isEnabled").value(false));
        withToken(delete(followPath), uid, "google.com").andExpect(jsonPath("$.data.isFollowing").value(false));

        // 틀리거나 만료된 토큰: 공개 상세는 열리고 viewer 만 없음
        for (String authorization : List.of("Bearer nope", "Basic nope", "Bearer " + FirebaseTestTokens.createToken(uid, "google.com",
                Instant.now().minus(2, ChronoUnit.DAYS)))) {
            mockMvc.perform(get("/api/v1/articles/" + followed.getId()).header(HttpHeaders.AUTHORIZATION, authorization))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.viewer").isEmpty());
        }

        // 철회 기사는 따라갈 수 없음
        Article withdrawn = articleTestWriter.saveArticle(Instant.now(), ArticleKind.NEWS, ArticleRegion.DOMESTIC, "GENERAL", false);
        jdbcTemplate.update("update article set withdrawn_at = now() where id = ?", withdrawn.getId());
        withToken(put("/api/v1/me/followed-articles/" + withdrawn.getId()), uid, "google.com").andExpect(status().isNotFound());

        // 100개 상한
        long accountId = accountRepository.findByFirebaseUid(uid).orElseThrow().getId();
        for (int index = 0; index < 99; index++) {
            Article extra = articleTestWriter.saveArticle(Instant.now(), ArticleKind.NEWS, ArticleRegion.DOMESTIC, "GENERAL", false);
            jdbcTemplate.update("insert into account_followed_article (account_id, article_id, followed_at, last_checked_at) "
                    + "values (?, ?, now(), now())", accountId, extra.getId());
        }
        // 남은 1자리에 동시에 8건 > 1건만 성공
        List<Callable<Integer>> followRequests = new ArrayList<>();
        for (int index = 0; index < 8; index++) {
            Article extra = articleTestWriter.saveArticle(Instant.now(), ArticleKind.NEWS, ArticleRegion.DOMESTIC, "GENERAL", false);
            followRequests.add(() -> withToken(put("/api/v1/me/followed-articles/" + extra.getId()), uid, "google.com")
                    .andReturn().getResponse().getStatus());
        }
        ExecutorService executor = Executors.newFixedThreadPool(followRequests.size());
        try {
            List<Integer> statusCodes = new ArrayList<>();
            for (Future<Integer> statusCode : executor.invokeAll(followRequests)) {
                statusCodes.add(statusCode.get(30, TimeUnit.SECONDS));
            }
            assertThat(statusCodes).containsOnlyOnce(200).filteredOn(statusCode -> statusCode == 409).hasSize(7);
        } finally {
            executor.shutdownNow();
        }
        withToken(put(followPath), uid, "google.com").andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("FOLLOW_LIMIT_EXCEEDED"));
    }

    @Test
    void pagesLikedArticlesNewestFirst() throws Exception {
        String uid = signInNewAccount();
        ArticleTestWriter articleTestWriter = new ArticleTestWriter(articleRepository, sourceRepository);
        withToken(get("/api/v1/me/liked-articles"), uid, "google.com").andExpect(jsonPath("$.data.items").isEmpty());
        long accountId = accountRepository.findByFirebaseUid(uid).orElseThrow().getId();
        for (int index = 0; index < 21; index++) {
            Article article = articleTestWriter.saveArticle(Instant.now(), ArticleKind.NEWS, ArticleRegion.DOMESTIC, "GENERAL", false);
            jdbcTemplate.update("insert into article_like (article_id, account_id, created_at) values (?, ?, now() - make_interval(secs => ?))",
                    article.getId(), accountId, 100 - index);
        }

        JsonNode firstPage = readData(withToken(get("/api/v1/me/liked-articles"), uid, "google.com"));
        ContractShapes.assertSameShape(firstPage, readContract("me-liked-articles.json"));
        assertThat(firstPage.path("items").size()).isEqualTo(20);
        JsonNode secondPage = readData(withToken(
                get("/api/v1/me/liked-articles").param("cursor", firstPage.path("nextCursor").asText()), uid, "google.com"));
        assertThat(secondPage.path("items").size()).isEqualTo(1);
        assertThat(secondPage.path("nextCursor").isNull()).isTrue();
        withToken(get("/api/v1/me/liked-articles").param("cursor", "bad"), uid, "google.com").andExpect(status().isBadRequest());
    }

    @Test
    void linkedPushDeviceUsesAccountValuesAndSignOutCopiesThemBack() throws Exception {
        String uid = signInNewAccount();
        String pushToken = "ExponentPushToken[link-" + UUID.randomUUID() + "]";
        withToken(put("/api/v1/me/interests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"productCodes\":[\"fortinet\"],\"fieldCodes\":[],\"ecosystemCodes\":[]}"), uid, "google.com");

        // 로그인 토큰과 함께 기기 등록: 요청 관심 기술은 무시하고 계정 값
        withToken(put("/api/v1/push-devices").contentType(MediaType.APPLICATION_JSON).content("""
                {"pushToken":"%s","platform":"ANDROID","enabledAlertCategories":["KEV"],
                 "interests":{"productCodes":[],"fieldCodes":["web-app"],"ecosystemCodes":[]},
                 "digest":{"deliveryMode":"DIGEST","digestTime":"08:00"}}
                """.formatted(pushToken)), uid, "google.com")
                .andExpect(jsonPath("$.data.interests.productCodes[0]").value("fortinet"))
                .andExpect(jsonPath("$.data.interests.fieldCodes").isEmpty());
        PushDevice linkedDevice = pushDeviceRepository.findByPushToken(pushToken).orElseThrow();
        assertThat(linkedDevice.isLinkedToAccount()).isTrue();

        withToken(post("/api/v1/auth/sign-out").contentType(MediaType.APPLICATION_JSON)
                .content("{\"pushToken\":\"" + pushToken + "\"}"), uid, "google.com").andExpect(status().isNoContent());

        assertThat(jdbcTemplate.queryForObject("select account_id from push_device where push_token = ?", Long.class, pushToken))
                .isNull();
        assertThat(jdbcTemplate.queryForList("select code from push_device_interest i join push_device d on d.id = i.push_device_id"
                + " where d.push_token = ?", String.class, pushToken)).containsExactly("fortinet");
    }

    @Test
    void deletesAccountDataFromAppAndKeepsDeviceRow() throws Exception {
        String uid = signInNewAccount();
        long accountId = accountRepository.findByFirebaseUid(uid).orElseThrow().getId();
        String pushToken = "ExponentPushToken[delete-" + UUID.randomUUID() + "]";
        PushDevice pushDevice = PushDevice.create(pushToken, PushPlatform.IOS, EnumSet.of(AlertCategory.KEV));
        pushDevice.linkAccount(accountId);
        pushDeviceRepository.save(pushDevice);
        withToken(put("/api/v1/me/interests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"productCodes\":[\"fortinet\"],\"fieldCodes\":[],\"ecosystemCodes\":[]}"), uid, "google.com");
        withToken(put("/api/v1/me/saved-articles/" + firstArticle.getId()), uid, "google.com");
        withToken(put("/api/v1/articles/" + firstArticle.getId() + "/like"), uid, "google.com")
                .andExpect(jsonPath("$.data.likeCount").value(1));

        withToken(delete("/api/v1/me"), uid, "google.com").andExpect(status().isNoContent());
        withToken(delete("/api/v1/me"), uid, "google.com").andExpect(status().isNoContent());

        assertThat(accountRepository.findByFirebaseUid(uid)).isEmpty();
        for (String table : List.of("account_saved_article", "account_read_article", "account_interest")) {
            assertThat(jdbcTemplate.queryForObject("select count(*) from " + table + " where account_id = ?", Long.class, accountId))
                    .as(table).isZero();
        }
        assertThat(jdbcTemplate.queryForObject("select count(*) from article_like", Long.class)).isZero();
        assertThat(pushDeviceRepository.findByPushToken(pushToken).orElseThrow().getAccountId()).isNull();
        assertThat(jdbcTemplate.queryForList("select code from push_device_interest i join push_device d on d.id = i.push_device_id"
                + " where d.push_token = ?", String.class, pushToken)).containsExactly("fortinet");
        withToken(get("/api/v1/me/state"), uid, "google.com").andExpect(jsonPath("$.errorCode").value("ACCOUNT_NOT_FOUND"));
        // Firebase 사용자는 서버가 지움 (두 번째 요청은 계정이 없어도 다시 확인)
        verify(firebaseAdminGateway, times(2)).deleteUser(uid);
        assertThat(jdbcTemplate.queryForObject("select count(*) from provider_cleanup_failure", Long.class)).isZero();
    }

    @Test
    void keepsFailedProviderCleanupForAdminRetry() throws Exception {
        String uid = signInNewAccount();
        long accountId = accountRepository.findByFirebaseUid(uid).orElseThrow().getId();
        doThrow(new IllegalStateException("down")).when(firebaseAdminGateway).deleteUser(uid);

        mockMvc.perform(post("/admin/accounts/" + accountId + "/delete").param("reason", "이메일 삭제 요청")
                        .with(user(ADMIN_USERNAME).roles("ADMIN")).with(csrf()))
                .andExpect(flash().attribute("remainingFirebaseUid", uid));
        verify(firebaseAdminGateway, times(3)).deleteUser(uid);
        assertThat(accountRepository.findById(accountId)).isEmpty();
        long failureId = jdbcTemplate.queryForObject("select id from provider_cleanup_failure where firebase_uid = ?", Long.class, uid);
        getAsAdmin("/admin/accounts").andExpect(content().string(containsString(uid)))
                .andExpect(content().string(containsString("Firebase 사용자 삭제")));

        doNothing().when(firebaseAdminGateway).deleteUser(uid);
        mockMvc.perform(post("/admin/accounts/cleanup-failures/" + failureId + "/retry")
                .with(user(ADMIN_USERNAME).roles("ADMIN")).with(csrf())).andExpect(status().is3xxRedirection());
        assertThat(jdbcTemplate.queryForObject("select count(*) from provider_cleanup_failure", Long.class)).isZero();
    }

    @Test
    void recordsPendingKakaoUnlinkWhenKakaoAccountIsDeleted() throws Exception {
        String uid = "kakao:" + System.nanoTime();
        String token = FirebaseTestTokens.createToken(uid, "custom", Instant.now().truncatedTo(ChronoUnit.SECONDS),
                claims -> claims.claim("provider", "KAKAO"));
        mockMvc.perform(post("/api/v1/auth/sign-in").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"platform\":\"IOS\"}"))
                .andExpect(jsonPath("$.data.account.provider").value("KAKAO"));

        mockMvc.perform(delete("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        assertThat(jdbcTemplate.queryForList("select task from provider_cleanup_failure where firebase_uid = ?", String.class, uid))
                .containsExactly("KAKAO_UNLINK");
    }

    @Test
    void deletesOnlyAccountsUnseenForTwoYears() throws Exception {
        String inactiveUid = signInNewAccount();
        String activeUid = signInNewAccount();
        jdbcTemplate.update("update account set last_seen_at = now() - interval '2 years' - interval '1 day' where firebase_uid = ?",
                inactiveUid);
        jdbcTemplate.update("update account set last_seen_at = now() - interval '2 years' + interval '1 day' where firebase_uid = ?",
                activeUid);

        assertThat(accountDeletionService.deleteInactiveAccounts()).isEqualTo(1);

        assertThat(accountRepository.findByFirebaseUid(inactiveUid)).isEmpty();
        assertThat(accountRepository.findByFirebaseUid(activeUid)).isPresent();
    }

    @Test
    void adminPagesRenderAndAdminDeletesAccountWithAudit() throws Exception {
        getAsAdmin("/admin/retention").andExpect(status().isOk())
                .andExpect(content().string(containsString("아직 앱 열림 기록이 없어요")))
                .andExpect(content().string(containsString("최근 7일 동안 누른 좋아요가 없어요")));
        getAsAdmin("/admin/accounts").andExpect(status().isOk()).andExpect(content().string(containsString("계정 번호로 찾기")));

        String uid = signInNewAccount();
        long accountId = accountRepository.findByFirebaseUid(uid).orElseThrow().getId();
        String today = LocalDate.now(java.time.ZoneId.of("Asia/Seoul")).toString();
        postJson("/api/v1/app-opens", "{\"firstOpenedOn\":\"" + today + "\",\"platform\":\"ANDROID\"}");
        withToken(put("/api/v1/articles/" + firstArticle.getId() + "/like"), uid, "google.com");

        getAsAdmin("/admin/retention").andExpect(content().string(containsString(toCohortWeekStart(today) + " 주")))
                .andExpect(content().string(containsString("/admin/briefings/" + firstArticle.getId())));
        getAsAdmin("/admin/retention?platform=IOS").andExpect(status().isOk());
        getAsAdmin("/admin").andExpect(content().string(containsString("어제 앱 연 기기")))
                .andExpect(content().string(containsString("href=\"/admin/accounts\"")));
        getAsAdmin("/admin/accounts/search?accountId=" + accountId)
                .andExpect(status().is3xxRedirection());
        getAsAdmin("/admin/accounts/" + accountId).andExpect(status().isOk())
                .andExpect(content().string(containsString(uid)));
        getAsAdmin("/admin/accounts/999999999").andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("flashError", containsString("ACCOUNT_NOT_FOUND")));

        // 사유 없으면 거부, 있으면 삭제 + Firebase 사용자 삭제 + 감사 기록
        mockMvc.perform(post("/admin/accounts/" + accountId + "/delete").with(user(ADMIN_USERNAME).roles("ADMIN")).with(csrf()))
                .andExpect(flash().attribute("flashError", containsString("INVALID_REQUEST")));
        mockMvc.perform(post("/admin/accounts/" + accountId + "/delete").param("reason", "이메일 삭제 요청")
                        .with(user(ADMIN_USERNAME).roles("ADMIN")).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("remainingFirebaseUid", (Object) null));
        verify(firebaseAdminGateway).deleteUser(uid);
        assertThat(accountRepository.findById(accountId)).isEmpty();
        assertThat(adminAuditLogRepository.findAll()).anySatisfy(auditLog -> {
            assertThat(auditLog.getAction()).isEqualTo(AdminAuditAction.ACCOUNT_DELETE);
            assertThat(auditLog.getTargetId()).isEqualTo(String.valueOf(accountId));
        });
    }

    private static String kakaoExchangeBody(String nonce) {
        return "{\"idToken\":\"" + KakaoTestTokens.createToken("12345", Instant.now(), claims -> claims.claim("nonce", nonce))
                + "\",\"rawNonce\":\"" + nonce + "\"}";
    }

    private void expectKakaoTokenRejected(String body) throws Exception {
        postJson(KAKAO_EXCHANGE_PATH, body).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("AUTH_PROVIDER_TOKEN_INVALID"));
    }

    private static String toSha256(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    private String signInNewAccount() throws Exception {
        String uid = "uid-" + UUID.randomUUID();
        withToken(post("/api/v1/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                .content("{\"platform\":\"IOS\",\"pushToken\":null,\"deviceState\":{}}"),
                uid, "google.com").andExpect(status().isOk());
        return uid;
    }

    private static String signInBody(String pushToken, String productCodes, String deliveryMode,
                                     String digestTime, String savedArticles, String readArticleIds) {
        return """
                {"platform":"IOS","pushToken":%s,
                 "deviceState":{"interests":{"productCodes":%s,"fieldCodes":["network"],"ecosystemCodes":[]},
                 "digest":{"deliveryMode":"%s","digestTime":"%s"},"savedArticles":%s,"readArticleIds":%s}}
                """.formatted(pushToken == null ? "null" : "\"" + pushToken + "\"", productCodes,
                deliveryMode, digestTime, savedArticles, readArticleIds);
    }

    private ResultActions withToken(MockHttpServletRequestBuilder request, String uid, String signInProvider) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION,
                "Bearer " + FirebaseTestTokens.createToken(uid, signInProvider, Instant.now().truncatedTo(ChronoUnit.SECONDS))));
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions putJson(String path, String body) throws Exception {
        return mockMvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static MockHttpServletRequestBuilder putJsonRequest(String path, String body) {
        return put(path).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions getAsAdmin(String path) throws Exception {
        return mockMvc.perform(get(path).with(user(ADMIN_USERNAME).roles("ADMIN")));
    }

    private JsonNode readData(ResultActions resultActions) throws Exception {
        String responseBody = resultActions.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(responseBody).path("data");
    }

    private JsonNode readContract(String fileName) throws Exception {
        return ContractShapes.readContract(objectMapper, fileName);
    }

    // 코호트 표의 주 표시: 그 날짜가 속한 주의 월요일
    private static String toCohortWeekStart(String date) {
        return LocalDate.parse(date).with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)).toString();
    }
}
