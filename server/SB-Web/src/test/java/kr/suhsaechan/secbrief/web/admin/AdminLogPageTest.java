package kr.suhsaechan.secbrief.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.zip.GZIPInputStream;
import kr.suhsaechan.secbrief.web.filter.RequestIdFilter;
import kr.suhsaechan.secbrief.web.support.AdminTestAccounts;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.FileSystemUtils;

/**
 * 관리자 로그 화면 (파일 + DB): 로그인 필요, 거른 로그·오류 묶음 표시, 가린 값만 보임, .gz 내려받기 + 관리자 기록, 요청 id 응답 헤더
 * 시험용 인스턴스 폴더(page-test)에 줄을 직접 써서 봄 (실제 서버 로그와 섞이지 않게 instance 로 거름)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminLogPageTest extends PostgresContainerTestSupport {

    private static final String TEST_INSTANCE = "page-test";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Value("${secbrief.logging.directory}")
    private String logDirectory;

    private final String adminUsername = AdminTestAccounts.randomUsername();

    @BeforeEach
    void writeTestLogLines() throws IOException {
        Path instanceDirectory = Files.createDirectories(Path.of(logDirectory, TEST_INSTANCE));
        Instant now = Instant.now();
        Files.write(instanceDirectory.resolve("secbrief.log"), List.of(
                toJsonLine(now.minusSeconds(30), "INFO", "page-req-1", "[page test] collected : new=1"),
                toJsonLine(now.minusSeconds(20), "ERROR", "page-req-2", "[page test] failed 500 : token=leakedvalue9"),
                toJsonLine(now.minusSeconds(10), "ERROR", "page-req-3", "[page test] failed 500 : token=leakedvalue9")),
                StandardCharsets.UTF_8);
    }

    @AfterEach
    void removeTestLogLines() throws IOException {
        FileSystemUtils.deleteRecursively(Path.of(logDirectory, TEST_INSTANCE));
        jdbcTemplate.update("delete from admin_audit_log where admin_username = ?", adminUsername);
    }

    @Test
    void requiresAdminLoginAndReturnsRequestIdHeader() throws Exception {
        mockMvc.perform(get("/admin/logs").header(RequestIdFilter.REQUEST_ID_HEADER, "qa-request-1"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/admin/login"))
                .andExpect(header().string(RequestIdFilter.REQUEST_ID_HEADER, "qa-request-1"));
    }

    @Test
    void showsFilteredEntriesMaskedOnly() throws Exception {
        mockMvc.perform(get("/admin/logs").param("instance", TEST_INSTANCE).param("level", "ERROR")
                        .with(user(adminUsername).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("[page test] failed 500 : token=***")))
                .andExpect(content().string(not(containsString("leakedvalue9"))))
                .andExpect(content().string(not(containsString("collected : new=1"))));
    }

    @Test
    void groupsErrorsOnErrorsTab() throws Exception {
        mockMvc.perform(get("/admin/logs").param("tab", "errors").param("instance", TEST_INSTANCE)
                        .with(user(adminUsername).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("[page test] failed # : token=***")))
                .andExpect(content().string(containsString("page-req-3")));
    }

    @Test
    void downloadsGzipAndRecordsAudit() throws Exception {
        byte[] downloadBytes = mockMvc.perform(get("/admin/logs/download").param("format", "gz")
                        .param("instance", TEST_INSTANCE).param("level", "TRACE")
                        .with(user(adminUsername).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("application/gzip")))
                .andExpect(header().string("Content-Disposition", containsString("secbrief-logs-page-test-")))
                .andReturn().getResponse().getContentAsByteArray();

        String downloadText = new String(new GZIPInputStream(new ByteArrayInputStream(downloadBytes)).readAllBytes(),
                StandardCharsets.UTF_8);
        assertThat(downloadText).contains("[page-test] [page-req-1]").contains("token=***").doesNotContain("leakedvalue9");
        assertThat(jdbcTemplate.queryForObject("select count(*) from admin_audit_log where admin_username = ? "
                + "and action = 'LOG_DOWNLOAD' and target_id = ?", Long.class, adminUsername, TEST_INSTANCE)).isEqualTo(1);
    }

    private static String toJsonLine(Instant timestamp, String level, String requestId, String message) {
        return "{\"ts\":\"" + timestamp.atOffset(ZoneOffset.ofHours(9)) + "\",\"level\":\"" + level
                + "\",\"logger\":\"kr.test.PageTest\",\"thread\":\"main\",\"requestId\":\"" + requestId
                + "\",\"instance\":\"" + TEST_INSTANCE + "\",\"message\":\"" + message + "\"}";
    }
}
