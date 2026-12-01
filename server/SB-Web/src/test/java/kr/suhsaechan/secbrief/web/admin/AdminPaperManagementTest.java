package kr.suhsaechan.secbrief.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import kr.suhsaechan.secbrief.web.support.AdminTestAccounts;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * 보안 논문 관리 (DB, #193): 숨기기·다시 보이기 + 감사 기록, 다시 요약(초록 없음 거부·있으면 대기), 분야 바꾸기,
 * 연구 분야 추가·중복·기타 숨김 거부, 트렌드 단락 고치기·게시·숨기기, 출처 탭 KCI 키 필요 배지·초록 범위 바꾸기
 * 만든 논문·트렌드·분야는 테스트 뒤에 지움
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminPaperManagementTest extends PostgresContainerTestSupport {

    private static final String PAPERS_PATH = "/admin/papers";
    private static final String TEST_EXTERNAL_ID_PREFIX = "admin-paper-test-";
    private static final String NEW_TOPIC_CODE = "ADMIN_TEST_TOPIC";
    private static final String TEST_TREND_WEEK = "2020-02-03";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final String adminUsername = AdminTestAccounts.randomUsername();

    @AfterEach
    void removeCreatedRows() {
        jdbcTemplate.update("delete from paper_trend_week where week_start_date = cast(? as date)", TEST_TREND_WEEK);
        jdbcTemplate.update("delete from paper where external_id like ?", TEST_EXTERNAL_ID_PREFIX + "%");
        jdbcTemplate.update("delete from paper_topic where code = ?", NEW_TOPIC_CODE);
        jdbcTemplate.update("update paper_topic set is_visible = true where code = 'OTHER'");
        jdbcTemplate.update("update source set paper_abstract_use = 'SUMMARIZE' where code = 'NDSS'");
    }

    @Test
    void hidesAndShowsPaperWithAuditRows() throws Exception {
        long paperId = insertPaper("hide", "abstract text", "DONE");

        perform(post(PAPERS_PATH + "/" + paperId + "/visibility").param("hidden", "true"))
                .andExpect(redirectedUrl(PAPERS_PATH + "/" + paperId))
                .andExpect(flash().attribute("flashMessage", containsString("숨겼어요")));
        assertThat(readPaper(paperId).get("hidden_at")).isNotNull();

        perform(post(PAPERS_PATH + "/" + paperId + "/visibility").param("hidden", "false"))
                .andExpect(flash().attribute("flashMessage", containsString("다시 보여요")));
        assertThat(readPaper(paperId).get("hidden_at")).isNull();
        assertThat(countAudit("PAPER_HIDE", paperId)).isEqualTo(1);
        assertThat(countAudit("PAPER_SHOW", paperId)).isEqualTo(1);
    }

    @Test
    void rejectsResummaryWithoutAbstractAndQueuesWithAbstract() throws Exception {
        long noAbstractPaperId = insertPaper("no-abstract", null, "NO_ABSTRACT");
        perform(post(PAPERS_PATH + "/" + noAbstractPaperId + "/resummary"))
                .andExpect(flash().attribute("flashError", containsString("PAPER_ABSTRACT_NOT_AVAILABLE")));
        assertThat(readPaper(noAbstractPaperId).get("summary_status")).isEqualTo("NO_ABSTRACT");

        long failedPaperId = insertPaper("failed", "abstract text", "FAILED");
        perform(post(PAPERS_PATH + "/" + failedPaperId + "/resummary"))
                .andExpect(flash().attribute("flashMessage", containsString("요약 대기에 넣었어요")));
        Map<String, Object> failedPaper = readPaper(failedPaperId);
        assertThat(failedPaper.get("summary_status")).isEqualTo("PENDING");
        assertThat(failedPaper.get("summary_attempt_count")).isEqualTo(0);
        assertThat(countAudit("PAPER_SUMMARY_RETRY", failedPaperId)).isEqualTo(1);
        // 상세에도 초록 원문은 나오지 않음
        perform(get(PAPERS_PATH + "/" + failedPaperId)).andExpect(status().isOk())
                .andExpect(content().string(containsString("초록 보관 중")))
                .andExpect(content().string(not(containsString("abstract text"))));
    }

    @Test
    void changesTopicOnlyToExistingTopic() throws Exception {
        long paperId = insertPaper("topic", null, "NO_ABSTRACT");
        perform(post(PAPERS_PATH + "/" + paperId + "/topic").param("topicCode", "NO_SUCH_TOPIC"))
                .andExpect(flash().attribute("flashError", containsString("PAPER_TOPIC_NOT_FOUND")));

        perform(post(PAPERS_PATH + "/" + paperId + "/topic").param("topicCode", "CRYPTOGRAPHY"))
                .andExpect(flash().attribute("flashMessage", containsString("바꿨어요")));
        Map<String, Object> paper = readPaper(paperId);
        assertThat(paper.get("topic_code")).isEqualTo("CRYPTOGRAPHY");
        assertThat(paper.get("is_topic_set_by_admin")).isEqualTo(true);
    }

    @Test
    void createsTopicAndRejectsDuplicateBadCodeAndHidingOther() throws Exception {
        postCreateTopic(NEW_TOPIC_CODE).andExpect(redirectedUrl(PAPERS_PATH + "?tab=topics"))
                .andExpect(flash().attribute("flashMessage", containsString("추가했어요")));
        assertThat(jdbcTemplate.queryForObject("select count(*) from paper_topic where code = ?", Long.class, NEW_TOPIC_CODE))
                .isEqualTo(1);
        postCreateTopic(NEW_TOPIC_CODE).andExpect(flash().attribute("flashError", containsString("PAPER_TOPIC_DUPLICATED")));
        postCreateTopic("bad code").andExpect(flash().attribute("flashError", containsString("PAPER_TOPIC_CODE_INVALID")));

        long otherTopicId = jdbcTemplate.queryForObject("select id from paper_topic where code = 'OTHER'", Long.class);
        perform(post(PAPERS_PATH + "/topics/" + otherTopicId + "/visibility").param("visible", "false"))
                .andExpect(flash().attribute("flashError", containsString("PAPER_TOPIC_OTHER_LOCKED")));
        assertThat(jdbcTemplate.queryForObject("select is_visible from paper_topic where id = ?", Boolean.class, otherTopicId))
                .isTrue();
        perform(get(PAPERS_PATH + "?tab=topics")).andExpect(content().string(containsString(NEW_TOPIC_CODE)));
    }

    @Test
    void editsPublishesAndHidesTrendSummary() throws Exception {
        long trendWeekId = jdbcTemplate.queryForObject("insert into paper_trend_week (week_start_date, topic_code, paper_count, "
                + "previous_week_count, representative_paper_ids, status, generated_at) "
                + "values (cast(? as date), 'NETWORK', 2, 1, '', 'DRAFT', now()) returning id", Long.class, TEST_TREND_WEEK);
        String trendsPath = PAPERS_PATH + "?tab=trends&week=" + TEST_TREND_WEEK;

        perform(post(PAPERS_PATH + "/trends/" + trendWeekId + "/summary").param("trendSummary", "  관리자가 쓴 단락  "))
                .andExpect(redirectedUrl(trendsPath))
                .andExpect(flash().attribute("flashMessage", containsString("저장했어요")));
        perform(post(PAPERS_PATH + "/trends/" + trendWeekId + "/publish"))
                .andExpect(flash().attribute("flashMessage", containsString("게시했어요")));
        Map<String, Object> trendWeek = jdbcTemplate.queryForMap("select trend_summary, status, edited_by from paper_trend_week "
                + "where id = ?", trendWeekId);
        assertThat(trendWeek.get("trend_summary")).isEqualTo("관리자가 쓴 단락");
        assertThat(trendWeek.get("status")).isEqualTo("PUBLISHED");
        assertThat(trendWeek.get("edited_by")).isEqualTo(adminUsername);

        perform(post(PAPERS_PATH + "/trends/" + trendWeekId + "/hide"))
                .andExpect(flash().attribute("flashMessage", containsString("숨겼어요")));
        assertThat(jdbcTemplate.queryForObject("select status from paper_trend_week where id = ?", String.class, trendWeekId))
                .isEqualTo("HIDDEN");
        perform(post(PAPERS_PATH + "/trends/999999999/publish"))
                .andExpect(flash().attribute("flashError", containsString("PAPER_TREND_NOT_FOUND")));
        perform(get(trendsPath)).andExpect(status().isOk()).andExpect(content().string(containsString("관리자가 쓴 단락")));
    }

    @Test
    void showsAbstractBackfillStatusLineWithDefaultSettings() throws Exception {
        // 초록 다시 받기 상태 한 줄 (#225): 기본 하루 상한 300, 쉬는 요약 대기 30
        perform(get(PAPERS_PATH)).andExpect(status().isOk())
                .andExpect(content().string(containsString("초록 다시 받기: ")))
                .andExpect(content().string(containsString("/300건 · 요약 대기 ")))
                .andExpect(content().string(containsString("/30건 · 남은 논문 ")));
    }

    @Test
    void showsKeyNeededBadgeForKciWithoutKey() throws Exception {
        perform(get(PAPERS_PATH + "?tab=sources")).andExpect(status().isOk())
                .andExpect(content().string(containsString("KCI_PAPERS")))
                .andExpect(content().string(containsString("키 필요")))
                .andExpect(content().string(containsString("KCI 키가 필요해요")))
                .andExpect(content().string(containsString("href=\"/admin/sources?kind=PAPER\"")));
        // 출처 관리 논문 거르기: 논문 출처만
        perform(get("/admin/sources?kind=PAPER")).andExpect(status().isOk())
                .andExpect(content().string(containsString("KCI_PAPERS")))
                .andExpect(content().string(not(containsString("UBUNTU_USN"))));
    }

    @Test
    void changesPaperAbstractUseOnlyForPaperSourceWithAudit() throws Exception {
        long ndssSourceId = jdbcTemplate.queryForObject("select id from source where code = 'NDSS'", Long.class);
        long articleSourceId = jdbcTemplate.queryForObject("select id from source where code = 'UBUNTU_USN'", Long.class);
        perform(get(PAPERS_PATH + "?tab=sources")).andExpect(status().isOk())
                .andExpect(content().string(containsString("/admin/papers/sources/" + ndssSourceId + "/abstract-use")))
                .andExpect(content().string(containsString("제목·링크만")));

        // NDSS 는 V0.18.7 부터 요약 (#221) > 제목·링크만으로 바꿔 봄 (끝나면 요약으로 되돌림)
        perform(post(PAPERS_PATH + "/sources/" + ndssSourceId + "/abstract-use").param("paperAbstractUse", "TITLE_LINK_ONLY"))
                .andExpect(redirectedUrl(PAPERS_PATH + "?tab=sources"))
                .andExpect(flash().attribute("flashMessage", containsString("제목·링크만")));
        assertThat(jdbcTemplate.queryForObject("select paper_abstract_use from source where id = ?", String.class, ndssSourceId))
                .isEqualTo("TITLE_LINK_ONLY");
        assertThat(countAudit("PAPER_SOURCE_ABSTRACT_USE_CHANGE", ndssSourceId)).isEqualTo(1);

        perform(post(PAPERS_PATH + "/sources/" + ndssSourceId + "/abstract-use").param("paperAbstractUse", "EVERYTHING"))
                .andExpect(flash().attribute("flashError", containsString("VALIDATION_ERROR")));
        perform(post(PAPERS_PATH + "/sources/" + articleSourceId + "/abstract-use").param("paperAbstractUse", "SUMMARIZE"))
                .andExpect(flash().attribute("flashError", containsString("RESOURCE_NOT_FOUND")));
        assertThat(jdbcTemplate.queryForObject("select paper_abstract_use from source where id = ?", String.class, articleSourceId))
                .isNull();
    }

    // 논문 1건 (arXiv 출처, 초록·요약 상태 지정), 반환: id
    private long insertPaper(String externalIdSuffix, String abstractText, String summaryStatus) {
        String externalId = TEST_EXTERNAL_ID_PREFIX + externalIdSuffix;
        return jdbcTemplate.queryForObject("insert into paper (source_id, external_id, title_key, title, venue_name, "
                + "published_at, collected_at, landing_url, abstract_text, summary_status, summary_attempt_count) "
                + "select id, ?, ?, ?, 'arXiv', now(), now(), 'https://arxiv.org/abs/0000.00001', ?, ?, 3 "
                + "from source where code = 'ARXIV_CS_CR' returning id",
                Long.class, externalId, externalId, "Admin paper test " + externalIdSuffix, abstractText, summaryStatus);
    }

    private Map<String, Object> readPaper(long paperId) {
        return jdbcTemplate.queryForMap("select hidden_at, summary_status, summary_attempt_count, topic_code, "
                + "is_topic_set_by_admin from paper where id = ?", paperId);
    }

    private long countAudit(String action, long paperId) {
        return jdbcTemplate.queryForObject("select count(*) from admin_audit_log where action = ? and admin_username = ? "
                + "and target_id = ?", Long.class, action, adminUsername, String.valueOf(paperId));
    }

    private ResultActions postCreateTopic(String code) throws Exception {
        return perform(post(PAPERS_PATH + "/topics").param("code", code).param("name", "테스트 분야")
                .param("aiDescription", "test topic").param("displayOrder", "900"));
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(user(adminUsername).roles("ADMIN")).with(csrf()));
    }
}
