package kr.suhsaechan.secbrief.application.admin.usage;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 요청 경로 > 이용 묶음: 공개 API 11종, 집계 대상이 아닌 경로(알림 점 확인·알림 누름·공유 버튼 기록 포함)는 빈 값
 */
class ApiUsageGroupTest {

    @ParameterizedTest
    @CsvSource({
            "/api/v1/today, TODAY",
            "/api/v1/articles, ARTICLE_LIST",
            "/api/v1/articles/search, SEARCH",
            "/api/v1/articles/123, ARTICLE_DETAIL",
            "/api/v1/articles/123/image, ARTICLE_IMAGE",
            "/api/v1/keywords/trending, KEYWORD",
            "/api/v1/trends/weekly, TREND",
            "/api/v1/sources, SOURCE",
            "/api/v1/push-devices, PUSH_DEVICE",
            "/api/v1/notifications, NOTIFICATION",
            "/api/v1/notifications/42, NOTIFICATION",
            "/api/v1/papers, PAPER",
            "/api/v1/papers/7, PAPER",
            "/api/v1/papers/trends, PAPER"
    })
    void classifiesPublicApiPaths(String requestPath, ApiUsageGroup expectedGroup) {
        assertThat(ApiUsageGroup.fromRequestPath(requestPath)).contains(expectedGroup);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/health", "/api/v1/", "/api/v1/unknown", "/api/v1/articles/1/image/extra",
            "/api/v1/today/extra", "/api/v1/notifications/latest", "/api/v1/notifications/42/opens", "/api/v1/share-events",
            "/api/v1/articles/by-ids", "/api/v1/articles/12/like", "/api/v1/articles/likes/state", "/api/v1/app-opens",
            "/api/v1/usage-events", "/api/v1/auth/sign-in", "/api/v1/me/state", "/admin", "/actuator/health", ""})
    void ignoresPathsOutsideUsageGroups(String requestPath) {
        assertThat(ApiUsageGroup.fromRequestPath(requestPath)).isEmpty();
    }

    @Test
    void ignoresNullPath() {
        assertThat(ApiUsageGroup.fromRequestPath(null)).isEmpty();
    }

    @Test
    void screenViewGroupsExcludeImageAndEventCounts() {
        assertThat(ApiUsageGroup.screenViewGroups())
                .hasSize(10)
                .doesNotContain(ApiUsageGroup.ARTICLE_IMAGE, ApiUsageGroup.SHARE_PAGE_VIEW, ApiUsageGroup.NOTIFICATION_OPEN,
                        ApiUsageGroup.PUSH_ACCEPTED);
    }

    // 리텐션 이벤트 11개 · 계정 9개 (#127, #243): 화면 요청 수에 섞이지 않음
    @Test
    void retentionAndAccountGroupsAreSeparateKinds() {
        assertThat(ApiUsageGroup.groupsOf(ApiUsageKind.RETENTION)).hasSize(11).contains(ApiUsageGroup.ARTICLE_SAVE,
                ApiUsageGroup.REACTION_RATE_LIMITED);
        assertThat(ApiUsageGroup.groupsOf(ApiUsageKind.ACCOUNT)).hasSize(9).contains(ApiUsageGroup.ACCOUNT_SIGN_UP,
                ApiUsageGroup.ACCOUNT_APPLE_REVOKE_FAILED, ApiUsageGroup.ACCOUNT_PROVIDER_CLEANUP_FAILED);
    }

    // api_usage_daily.usage_group varchar(32)
    @Test
    void everyGroupNameFitsUsageGroupColumn() {
        assertThat(ApiUsageGroup.values()).allSatisfy(group -> assertThat(group.name().length()).isLessThanOrEqualTo(32));
    }
}
