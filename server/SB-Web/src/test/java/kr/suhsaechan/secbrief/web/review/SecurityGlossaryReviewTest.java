package kr.suhsaechan.secbrief.web.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.suhsaechan.secbrief.application.glossary.SecurityGlossaryService;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityGlossaryReviewTest extends PostgresContainerTestSupport {
    private static final String API = "/api/v1/glossary";
    private static final String CISA = "https://www.cisa.gov/known-exploited-vulnerabilities-catalog";

    @Autowired private MockMvc mvc;
    @Autowired private SecurityGlossaryService glossary;

    @Test
    void keepsDraftsPrivateUntilAnAdminConfirmsTheSource() throws Exception {
        long draft = glossary.propose("kev", "공개하면 볼 수 있는 예시 풀이", CISA, true);
        long rejected = glossary.propose("kev", "반려했다면 숨겨야 하는 풀이", CISA, true);
        mvc.perform(get(API))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].code", hasItem("privilege-escalation")))
                .andExpect(jsonPath("$.data[*].code", hasItem("kev")))
                .andExpect(content().string(not(containsString("예시 풀이"))));

        mvc.perform(get("/admin/glossary").with(user("glossary-reviewer").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(content().string(containsString("풀이 초안 보내기")));
        mvc.perform(post("/admin/reviews/items/{id}/actions/publish", draft).with(csrf()))
                .andExpect(status().is3xxRedirection());
        process(draft, "publish", "");
        assertThat(glossary.publishedTerms()).anyMatch(term ->
                term.code().equals("kev") && term.definition().equals("CISA에서 운영하는 실제 악용된 취약점 목록"));

        process(draft, "publish", "confirmed");
        process(rejected, "reject", "");
        mvc.perform(get(API))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.code == 'kev')].definition", hasItem("공개하면 볼 수 있는 예시 풀이")))
                .andExpect(jsonPath("$.data[?(@.code == 'kev')].sourceUrl", hasItem(CISA)))
                .andExpect(content().string(not(containsString("반려했다면"))));
    }

    private void process(long id, String action, String sourceChecked) throws Exception {
        mvc.perform(post("/admin/reviews/items/{id}/actions/{action}", id, action)
                        .with(user("glossary-reviewer").roles("ADMIN")).with(csrf())
                        .param("sourceChecked", sourceChecked))
                .andExpect(status().is3xxRedirection());
    }
}
