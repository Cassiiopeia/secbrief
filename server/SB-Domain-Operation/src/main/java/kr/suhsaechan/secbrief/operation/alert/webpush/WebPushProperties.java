package kr.suhsaechan.secbrief.operation.alert.webpush;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 웹 알림 설정 (application.yml secbrief.operator-alert.web-push)
 * allowedEndpointHostSuffixes: 받는 구독 주소 호스트 끝부분 (푸시 서비스만, 서버가 임의 주소를 부르지 않게)
 * isHttpEndpointAllowed: http 구독 주소 허용 (로컬 점검용 가짜 푸시 서비스만, 운영은 false)
 * subject: 푸시 서비스가 볼 연락처 (VAPID sub, https 주소)
 */
@ConfigurationProperties(prefix = "secbrief.operator-alert.web-push")
public record WebPushProperties(List<String> allowedEndpointHostSuffixes, boolean isHttpEndpointAllowed, String subject) {

    public WebPushProperties {
        allowedEndpointHostSuffixes = allowedEndpointHostSuffixes == null ? List.of() : List.copyOf(allowedEndpointHostSuffixes);
    }
}
