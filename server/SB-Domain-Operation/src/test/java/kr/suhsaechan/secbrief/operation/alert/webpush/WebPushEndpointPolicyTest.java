package kr.suhsaechan.secbrief.operation.alert.webpush;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 구독 주소 검사: 허용한 푸시 서비스(하위 도메인 포함)만, https 만 (점검 설정이면 http), 사용자 정보·길이 초과 거부
 */
class WebPushEndpointPolicyTest {

    private static final int MAXIMUM_LENGTH = 1000;
    private static final List<String> PUSH_SERVICE_HOSTS =
            List.of("fcm.googleapis.com", "push.services.mozilla.com", "notify.windows.com", "push.apple.com");

    private final WebPushEndpointPolicy policy =
            new WebPushEndpointPolicy(new WebPushProperties(PUSH_SERVICE_HOSTS, false, "https://example.test/"));

    @Test
    void allowsKnownPushServices() {
        assertThat(policy.isAllowedEndpoint("https://fcm.googleapis.com/fcm/send/abc", MAXIMUM_LENGTH)).isTrue();
        assertThat(policy.isAllowedEndpoint("https://updates.push.services.mozilla.com/wpush/v2/abc", MAXIMUM_LENGTH)).isTrue();
        assertThat(policy.isAllowedEndpoint("https://wns2-par02p.notify.windows.com/w/?token=abc", MAXIMUM_LENGTH)).isTrue();
        assertThat(policy.isAllowedEndpoint("https://web.push.apple.com/abc", MAXIMUM_LENGTH)).isTrue();
    }

    @Test
    void rejectsOtherHostsSchemesAndTricks() {
        assertThat(policy.isAllowedEndpoint("https://evil.example/fcm.googleapis.com", MAXIMUM_LENGTH)).isFalse();
        assertThat(policy.isAllowedEndpoint("https://fcm.googleapis.com.evil.example/x", MAXIMUM_LENGTH)).isFalse();
        assertThat(policy.isAllowedEndpoint("https://user@fcm.googleapis.com/x", MAXIMUM_LENGTH)).isFalse();
        assertThat(policy.isAllowedEndpoint("http://fcm.googleapis.com/x", MAXIMUM_LENGTH)).isFalse();
        assertThat(policy.isAllowedEndpoint("https://fcm.googleapis.com/" + "a".repeat(MAXIMUM_LENGTH), MAXIMUM_LENGTH)).isFalse();
        assertThat(policy.isAllowedEndpoint(null, MAXIMUM_LENGTH)).isFalse();
    }
}
