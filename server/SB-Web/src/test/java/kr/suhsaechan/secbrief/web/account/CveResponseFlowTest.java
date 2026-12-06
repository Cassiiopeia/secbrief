package kr.suhsaechan.secbrief.web.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import kr.suhsaechan.secbrief.web.auth.FirebaseAdminGateway;
import kr.suhsaechan.secbrief.web.auth.FirebaseAuthConfig;
import kr.suhsaechan.secbrief.web.support.ArticleTestWriter;
import kr.suhsaechan.secbrief.web.support.ContractShapes;
import kr.suhsaechan.secbrief.web.support.FirebaseTestTokens;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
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
 * CVE 대응 기록 흐름 (DB, #243): 로그인 필수 > CVE ID 검증 > 남기기·상태 바꾸기·지우기 > 목록(최신 기사 연결, 철회 제외) > 계정별 분리
 * > 상한 1000 > 프로필 숫자 > 계정 삭제 연쇄, 응답 모양은 계약 예시(contract/me-cve-response*.json)와 같은지
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CveResponseFlowTest extends PostgresContainerTestSupport {

    private static final String CVE_ID = "CVE-2026-4242";
    private static final String CVE_RESPONSES_PATH = "/api/v1/me/cve-responses";
    private static final String GOOGLE_SIGN_IN_PROVIDER = "google.com";
    private static final int MAXIMUM_CVE_RESPONSE_COUNT = 1000;

    @TestBean(name = FirebaseAuthConfig.FIREBASE_JWK_SOURCE_BEAN, methodName = "testJwkSource")
    private JWKSource<SecurityContext> firebaseJwkSource;

    // 서비스 계정 대신 (Firebase 로 나가는 통신 없음)
    @MockitoBean
    private FirebaseAdminGateway firebaseAdminGateway;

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

    private Article olderArticle;
    private Article newerArticle;

    static JWKSource<SecurityContext> testJwkSource() {
        return FirebaseTestTokens.jwkSource();
    }

    @BeforeEach
    void saveArticlesAndClearAccounts() {
        when(firebaseAdminGateway.isConfigured()).thenReturn(true);
        jdbcTemplate.update("delete from provider_cleanup_failure");
        jdbcTemplate.update("delete from account");
        pushDeviceRepository.deleteAll();
        ArticleTestWriter articleTestWriter = new ArticleTestWriter(articleRepository, sourceRepository);
        Instant now = Instant.now();
        olderArticle = articleTestWriter.saveSourceArticle(SourceCode.NVD, CVE_ID + " 옛 소식", now.minus(2, ChronoUnit.DAYS), false);
        newerArticle = articleTestWriter.saveSourceArticle(SourceCode.NVD, CVE_ID + " 새 소식", now.minus(1, ChronoUnit.DAYS), false);
    }

    @Test
    void needsSignInAndRejectsMalformedRequests() throws Exception {
        mockMvc.perform(put(CVE_RESPONSES_PATH + "/" + CVE_ID).contentType(MediaType.APPLICATION_JSON).content(statusBody("CHECKED")))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.errorCode").value("AUTH_TOKEN_MISSING"));
        mockMvc.perform(get(CVE_RESPONSES_PATH)).andExpect(status().isUnauthorized());
        mockMvc.perform(delete(CVE_RESPONSES_PATH + "/" + CVE_ID)).andExpect(status().isUnauthorized());

        String uid = signInNewAccount();
        withToken(putJson(CVE_RESPONSES_PATH + "/NOT-A-CVE", statusBody("CHECKED")), uid).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_CVE_ID"));
        withToken(putJson(CVE_RESPONSES_PATH + "/CVE-2026-12", statusBody("CHECKED")), uid).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_CVE_ID"));
        withToken(delete(CVE_RESPONSES_PATH + "/NOT-A-CVE"), uid).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_CVE_ID"));
        withToken(putJson(CVE_RESPONSES_PATH + "/" + CVE_ID, statusBody("MAYBE")), uid).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MESSAGE_NOT_READABLE"));
        withToken(putJson(CVE_RESPONSES_PATH + "/" + CVE_ID, "{}"), uid).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        assertThat(countResponses()).isZero();
    }

    @Test
    void savesChangesStatusAndClearsWithoutDuplicatingRows() throws Exception {
        String uid = signInNewAccount();

        // 소문자·공백 CVE ID 도 대문자로 맞춰 저장
        JsonNode saved = readData(withToken(putJson(CVE_RESPONSES_PATH + "/cve-2026-4242", statusBody("CHECKED")), uid));
        assertThat(saved.path("cveId").asText()).isEqualTo(CVE_ID);
        assertThat(saved.path("status").asText()).isEqualTo("CHECKED");
        ContractShapes.assertSameShape(saved, readContract("me-cve-response.json"));

        // 같은 CVE 에 다시 남기면 상태만 바뀜 (행은 1개)
        JsonNode changed = readData(withToken(putJson(CVE_RESPONSES_PATH + "/" + CVE_ID, statusBody("ACTIONED")), uid));
        assertThat(changed.path("status").asText()).isEqualTo("ACTIONED");
        assertThat(Instant.parse(changed.path("updatedAt").asText())).isAfterOrEqualTo(Instant.parse(saved.path("updatedAt").asText()));
        assertThat(countResponses()).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("select created_at <= updated_at from account_cve_response", Boolean.class)).isTrue();

        // 지우기는 두 번 눌러도 204
        withToken(delete(CVE_RESPONSES_PATH + "/" + CVE_ID), uid).andExpect(status().isNoContent());
        withToken(delete(CVE_RESPONSES_PATH + "/" + CVE_ID), uid).andExpect(status().isNoContent());
        assertThat(countResponses()).isZero();
        assertThat(readData(withToken(get(CVE_RESPONSES_PATH), uid)).path("items")).isEmpty();
    }

    @Test
    void listsRecentFirstWithLatestActiveArticle() throws Exception {
        String uid = signInNewAccount();
        // 가장 새 기사는 철회됨 > 그 다음 기사(새 소식)로 연결
        Article withdrawnArticle = new ArticleTestWriter(articleRepository, sourceRepository)
                .saveSourceArticle(SourceCode.NVD, CVE_ID + " 철회된 소식", Instant.now(), false);
        jdbcTemplate.update("update article set withdrawn_at = now() where id = ?", withdrawnArticle.getId());
        withToken(putJson(CVE_RESPONSES_PATH + "/" + CVE_ID, statusBody("CHECKED")), uid).andExpect(status().isOk());
        // 기사가 없는 CVE 도 목록에 남고 기사 값은 null
        withToken(putJson(CVE_RESPONSES_PATH + "/CVE-2026-9999", statusBody("NOT_APPLICABLE")), uid).andExpect(status().isOk());
        withToken(putJson(CVE_RESPONSES_PATH + "/CVE-2026-8888", statusBody("ACTIONED")), uid).andExpect(status().isOk());

        JsonNode data = readData(withToken(get(CVE_RESPONSES_PATH), uid));

        assertThat(data.path("items").findValuesAsText("cveId")).containsExactly("CVE-2026-8888", "CVE-2026-9999", CVE_ID);
        JsonNode linked = data.path("items").get(2);
        assertThat(linked.path("articleId").asLong()).isEqualTo(newerArticle.getId());
        assertThat(linked.path("title").asText()).contains("새 소식");
        assertThat(linked.path("publisherName").asText()).isNotBlank();
        assertThat(data.path("items").get(0).path("articleId").isNull()).isTrue();
        assertThat(data.path("items").get(0).path("title").isNull()).isTrue();
        ContractShapes.assertSameShape(data, readContract("me-cve-responses.json"));
        assertThat(olderArticle.getId()).isNotEqualTo(linked.path("articleId").asLong());
    }

    @Test
    void keepsRecordsSeparatePerAccountAndCountsThemOnState() throws Exception {
        String firstUid = signInNewAccount();
        String secondUid = signInNewAccount();
        withToken(putJson(CVE_RESPONSES_PATH + "/" + CVE_ID, statusBody("CHECKED")), firstUid).andExpect(status().isOk());

        assertThat(readData(withToken(get(CVE_RESPONSES_PATH), secondUid)).path("items")).isEmpty();
        assertThat(readData(withToken(get("/api/v1/me/state"), firstUid)).path("counts").path("cveResponses").asInt()).isEqualTo(1);
        assertThat(readData(withToken(get("/api/v1/me/state"), secondUid)).path("counts").path("cveResponses").asInt()).isZero();
        // 다른 계정이 지워도 내 기록은 그대로
        withToken(delete(CVE_RESPONSES_PATH + "/" + CVE_ID), secondUid).andExpect(status().isNoContent());
        assertThat(countResponses()).isEqualTo(1);
    }

    @Test
    void stopsNewCveAtLimitButStillChangesExistingStatus() throws Exception {
        String uid = signInNewAccount();
        long accountId = jdbcTemplate.queryForObject("select id from account where firebase_uid = ?", Long.class, uid);
        // 상한만큼 채우기 (CVE-2000-0001 ~ CVE-2000-1000)
        jdbcTemplate.update("""
                insert into account_cve_response (account_id, cve_id, status, created_at, updated_at)
                select ?, 'CVE-2000-' || lpad(n::text, 4, '0'), 'CHECKED', now(), now() from generate_series(1, ?) n
                """, accountId, MAXIMUM_CVE_RESPONSE_COUNT);

        withToken(putJson(CVE_RESPONSES_PATH + "/" + CVE_ID, statusBody("CHECKED")), uid).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CVE_RESPONSE_LIMIT_EXCEEDED"));
        withToken(putJson(CVE_RESPONSES_PATH + "/CVE-2000-0001", statusBody("ACTIONED")), uid).andExpect(status().isOk());
        assertThat(countResponses()).isEqualTo(MAXIMUM_CVE_RESPONSE_COUNT);
    }

    @Test
    void deletesRecordsTogetherWithAccount() throws Exception {
        String uid = signInNewAccount();
        withToken(putJson(CVE_RESPONSES_PATH + "/" + CVE_ID, statusBody("CHECKED")), uid).andExpect(status().isOk());
        assertThat(countResponses()).isEqualTo(1);

        withToken(delete("/api/v1/me"), uid).andExpect(status().isNoContent());

        assertThat(countResponses()).isZero();
    }

    private long countResponses() {
        Long count = jdbcTemplate.queryForObject("select count(*) from account_cve_response", Long.class);
        return count == null ? 0 : count;
    }

    private static String statusBody(String status) {
        return "{\"status\":\"" + status + "\"}";
    }

    private String signInNewAccount() throws Exception {
        String uid = "uid-" + UUID.randomUUID();
        withToken(post("/api/v1/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                .content("{\"platform\":\"IOS\",\"pushToken\":null,\"deviceState\":{}}"), uid).andExpect(status().isOk());
        return uid;
    }

    private ResultActions withToken(MockHttpServletRequestBuilder request, String uid) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + FirebaseTestTokens.createToken(uid,
                GOOGLE_SIGN_IN_PROVIDER, Instant.now().truncatedTo(ChronoUnit.SECONDS))));
    }

    private static MockHttpServletRequestBuilder putJson(String path, String body) {
        return put(path).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private JsonNode readData(ResultActions resultActions) throws Exception {
        String responseBody = resultActions.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(responseBody).path("data");
    }

    private JsonNode readContract(String fileName) throws Exception {
        return ContractShapes.readContract(objectMapper, fileName);
    }
}
