package kr.suhsaechan.secbrief.application.feedback.admin;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 진단 JSON 해석: 요약 표, 시각순 타임라인, 실패 호출 표시, 요청 id 중복 제거, 형식이 달라도 화면은 열림
 */
class FeedbackDiagnosticsViewTest {

    private static final String DIAGNOSTICS_JSON = """
            {"schemaVersion":1,"collectedAt":"2026-11-29T03:00:05.000Z",
             "app":{"version":"0.10.1","buildNumber":"23","isDevelopmentBuild":false},
             "device":{"platform":"ANDROID","osVersion":"16","model":"Pixel 9"},
             "notifications":{"permissionStatus":"granted","interestCount":3,"isQuietHoursEnabled":true},
             "breadcrumbs":[{"at":"2026-11-29T03:00:00.000Z","path":"/"},{"at":"2026-11-29T03:00:03.000Z","path":"/articles/1134"}],
             "apiCalls":[
               {"at":"2026-11-29T03:00:01.000Z","method":"GET","path":"/api/v1/today","status":200,"durationMilliseconds":120,"requestId":"req-aaaa-0001"},
               {"at":"2026-11-29T03:00:04.000Z","method":"GET","path":"/api/v1/articles/1134","status":0,"durationMilliseconds":10000,"errorCode":"APP_TIMEOUT","requestId":"req-aaaa-0002"},
               {"at":"2026-11-29T03:00:04.500Z","method":"GET","path":"/api/v1/articles/1134","status":500,"requestId":"req-aaaa-0002"}],
             "logs":[{"at":"2026-11-29T03:00:02.000Z","level":"info","message":"started"},
                     {"at":"2026-11-29T03:00:04.200Z","level":"warn","message":"slow"}],
             "jsErrors":[{"at":"2026-11-29T03:00:04.800Z","name":"TypeError","message":"x is undefined","stack":"at a\\nat b","isFatal":false}]}
            """;

    @Test
    void parsesSummaryTimelineApiCallsAndRequestIds() {
        FeedbackDiagnosticsView view = FeedbackDiagnosticsView.parse(DIAGNOSTICS_JSON);

        assertThat(view.isReadable()).isTrue();
        assertThat(view.schemaVersion()).isEqualTo(1);
        // 서울 시각 (UTC+9)
        assertThat(view.collectedAtText()).isEqualTo("11-29 12:00:05");
        assertThat(view.summarySections()).extracting(FeedbackDiagnosticsView.SummarySection::title)
                .containsExactly("앱", "기기", "알림 설정 요약");
        assertThat(view.summarySections().get(0).rows()).extracting(FeedbackDiagnosticsView.LabelValue::value)
                .containsExactly("0.10.1", "23", "아니요");

        // 타임라인: 화면 2 + API 3 + 경고 1 (info 로그는 뺌) + JS 오류 1, 시각순
        assertThat(view.timelineEntries()).extracting(FeedbackDiagnosticsView.TimelineEntry::kind)
                .containsExactly("SCREEN", "API", "SCREEN", "API", "LOG", "API", "JS_ERROR");
        assertThat(view.apiCallRows()).extracting(FeedbackDiagnosticsView.ApiCallRow::isFailure).containsExactly(false, true, true);
        assertThat(view.requestIds()).containsExactly("req-aaaa-0001", "req-aaaa-0002");
        assertThat(view.logRows()).hasSize(2);
        assertThat(view.jsErrorRows()).singleElement().satisfies(jsError -> assertThat(jsError.stack()).contains("at b"));
    }

    @Test
    void opensWithMissingOrOddFields() {
        FeedbackDiagnosticsView view = FeedbackDiagnosticsView.parse("{\"apiCalls\":\"not array\",\"app\":{\"version\":\"\"},\"breadcrumbs\":[{}]}");
        assertThat(view.isReadable()).isTrue();
        assertThat(view.apiCallRows()).isEmpty();
        assertThat(view.summarySections()).isEmpty();
        assertThat(view.timelineEntries()).singleElement().satisfies(entry -> assertThat(entry.timeText()).isEqualTo("-"));

        assertThat(FeedbackDiagnosticsView.parse("not json").isReadable()).isFalse();
        assertThat(FeedbackDiagnosticsView.parse("[1,2]").isReadable()).isFalse();
        assertThat(FeedbackDiagnosticsView.parse(null).hasContent()).isFalse();
    }
}
