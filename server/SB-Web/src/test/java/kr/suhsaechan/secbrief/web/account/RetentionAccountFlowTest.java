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

    private String signInNewAccount() throws Exception {
        String uid = "uid-" + UUID.randomUUID();
        withToken(post("/api/v1/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                .content("{\"platform\":\"IOS\",\"pushToken\":null,\"deviceState\":{}}"),
                uid, "google.com").andExpect(status().isOk());
        return uid;
    }

    private ResultActions withToken(MockHttpServletRequestBuilder request, String uid, String signInProvider) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION,
                "Bearer " + FirebaseTestTokens.createToken(uid, signInProvider, Instant.now().truncatedTo(ChronoUnit.SECONDS))));
    }
}
