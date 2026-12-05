package kr.suhsaechan.secbrief.web.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Firebase ID 토큰 검증 설정 (secbrief.auth.firebase, 공개 값만): 프로젝트 ID, 공개키(JWK) 주소, 공개키 캐시 시간
 * 값 원본은 application.yml (코드 기본값 없음). 프로젝트 ID 가 비면 모든 토큰을 거부
 */
@ConfigurationProperties(prefix = "secbrief.auth.firebase")
public record FirebaseAuthProperties(String projectId, String jwkSetUri, Integer jwkCacheMinutes) {

    private static final String ISSUER_PREFIX = "https://securetoken.google.com/";

    /** 토큰 iss 기대값: https://securetoken.google.com/{프로젝트 ID} */
    public String toIssuer() {
        return ISSUER_PREFIX + projectId;
    }

    public boolean hasProjectId() {
        return projectId != null && !projectId.isBlank();
    }
}
