package kr.suhsaechan.secbrief.operation.alert.webpush;

import java.net.URI;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 구독 주소 검사: https(로컬 점검 설정이면 http 도) + 허용한 푸시 서비스 호스트 + 길이 상한 + 사용자 정보·쪽 번호 없음
 */
@Component
@RequiredArgsConstructor
public class WebPushEndpointPolicy {

    private static final String HTTPS_SCHEME = "https";
    private static final String HTTP_SCHEME = "http";

    private final WebPushProperties webPushProperties;

    public boolean isAllowedEndpoint(String endpoint, int maximumLength) {
        if (endpoint == null || endpoint.isBlank() || endpoint.length() > maximumLength) {
            return false;
        }
        URI endpointUri;
        try {
            endpointUri = URI.create(endpoint.strip());
        } catch (IllegalArgumentException exception) {
            return false;
        }
        return isAllowedScheme(endpointUri.getScheme()) && endpointUri.getRawUserInfo() == null
                && endpointUri.getHost() != null && isAllowedHost(endpointUri.getHost().toLowerCase(Locale.ROOT));
    }

    private boolean isAllowedScheme(String scheme) {
        return HTTPS_SCHEME.equalsIgnoreCase(scheme)
                || (webPushProperties.isHttpEndpointAllowed() && HTTP_SCHEME.equalsIgnoreCase(scheme));
    }

    // 호스트가 허용 끝부분과 같거나 그 하위 도메인 (예: fcm.googleapis.com, wns2-par02p.notify.windows.com)
    private boolean isAllowedHost(String host) {
        return webPushProperties.allowedEndpointHostSuffixes().stream()
                .map(suffix -> suffix.strip().toLowerCase(Locale.ROOT))
                .filter(suffix -> !suffix.isEmpty())
                .anyMatch(suffix -> host.equals(suffix) || host.endsWith("." + suffix));
    }
}
