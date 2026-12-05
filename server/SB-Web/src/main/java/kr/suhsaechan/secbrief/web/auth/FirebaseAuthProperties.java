package kr.suhsaechan.secbrief.web.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Firebase 설정 (secbrief.auth.firebase): 프로젝트 ID, 공개키(JWK) 주소, 공개키 캐시 시간, 서비스 계정 JSON(base64, 비밀값)
 * 값 원본은 application.yml (서비스 계정은 운영 설정). 프로젝트 ID 가 비면 모든 토큰을 거부
 */
@ConfigurationProperties(prefix = "secbrief.auth.firebase")
public record FirebaseAuthProperties(String projectId, String jwkSetUri, Integer jwkCacheMinutes, String serviceAccountJson) {

    private static final String ISSUER_PREFIX = "https://securetoken.google.com/";

    /** 토큰 iss 기대값: https://securetoken.google.com/{프로젝트 ID} */
    public String toIssuer() {
        return ISSUER_PREFIX + projectId;
    }

    public boolean hasProjectId() {
        return projectId != null && !projectId.isBlank();
    }

    public boolean hasServiceAccount() {
        return serviceAccountJson != null && !serviceAccountJson.isBlank();
    }

    // 설정 덤프·예외 메시지에 비밀값이 섞이지 않게
    @Override
    public String toString() {
        return "FirebaseAuthProperties[projectId=" + projectId + ", hasServiceAccount=" + hasServiceAccount() + "]";
    }
}
