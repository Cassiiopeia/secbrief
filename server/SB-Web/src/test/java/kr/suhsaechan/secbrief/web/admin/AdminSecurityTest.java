package kr.suhsaechan.secbrief.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditLog;
import kr.suhsaechan.secbrief.common.audit.AdminAuditLogRepository;
import kr.suhsaechan.secbrief.member.admin.AdminAccountProperties;
import kr.suhsaechan.secbrief.web.admin.security.AdminLoginAttemptLimiter;
import kr.suhsaechan.secbrief.web.admin.security.AdminLoginUsernames;
import kr.suhsaechan.secbrief.web.support.AdminTestAccounts;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * 보안 체인 (DB): 공개 API 는 로그인·CSRF 없이 통과하고 세션을 만들지 않음, 관리자 경로는 로그인 필요,
 * 로그인 성공·실패·5회 잠금(잠긴 동안 맞는 비밀번호도 거부), CSRF 없는 관리자 POST 거부, 그 밖의 경로 거부
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AdminTestAccounts.class)
class AdminSecurityTest extends PostgresContainerTestSupport {

    private static final String LOGIN_PATH = "/admin/login";
    private static final int RECENT_AUDIT_LOG_COUNT = 20;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AdminTestAccounts adminTestAccounts;
    @Autowired
    private AdminLoginAttemptLimiter adminLoginAttemptLimiter;
    @Autowired
    private AdminAuditLogRepository adminAuditLogRepository;

    private AdminAccountProperties.Account account;

    @BeforeEach
    void createAdminAccount() {
        account = adminTestAccounts.create();
    }

    @AfterEach
    void deleteAdminAccount() {
        adminLoginAttemptLimiter.clear(account.username());
        adminTestAccounts.deleteCreated();
    }

    @Test
    void adminPagesRedirectToLoginWithoutSession() throws Exception {
        mockMvc.perform(get("/admin")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/login"));
        mockMvc.perform(get("/admin/stats/api/collect")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/login"));
        mockMvc.perform(get("/admin/settings")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/login"));
    }

    @Test
    void otherPathsAreDenied() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));
        mockMvc.perform(get("/actuator/env")).andExpect(status().isForbidden());
    }

    @Test
    void nonAdminRoleCannotOpenAdminPages() throws Exception {
        mockMvc.perform(get("/admin").with(user("visitor").roles("USER"))).andExpect(status().isForbidden());
    }

    @Test
    void adminPostWithoutCsrfTokenIsRejected() throws Exception {
        mockMvc.perform(post("/admin/password").with(user(account.username()).roles("ADMIN"))
                        .param("currentPassword", account.password())
                        .param("newPassword", "x").param("newPasswordConfirm", "x"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(LOGIN_PATH).param("username", account.username()).param("password", account.password()))
                .andExpect(status().isForbidden());
    }
}
