package kr.suhsaechan.secbrief.application.operatoralert;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 관제소 알림 허브 설정 (application.yml secbrief.operator-alert.control-tower)
 * eventsUrl: 이벤트 입구, project: 관제소 프로젝트 id, token: 프로젝트 이벤트 토큰(비밀값, 운영 설정에만),
 * adminBaseUrl: 알림에 싣는 관리자 화면 주소 앞부분. token 이 비면 채널을 쉼
 */
@ConfigurationProperties(prefix = "secbrief.operator-alert.control-tower")
public record ControlTowerProperties(String eventsUrl, String project, String token, String adminBaseUrl) {

    public boolean isConfigured() {
        return hasText(eventsUrl) && hasText(project) && hasText(token);
    }

    private static boolean hasText(String text) {
        return text != null && !text.isBlank();
    }

    // 토큰이 설정 객체 출력에 섞이지 않게
    @Override
    public String toString() {
        return "ControlTowerProperties[project=" + project + ", isConfigured=" + isConfigured() + "]";
    }
}
