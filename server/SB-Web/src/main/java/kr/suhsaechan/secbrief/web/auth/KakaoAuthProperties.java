package kr.suhsaechan.secbrief.web.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 카카오 로그인 설정 (secbrief.auth.kakao): 네이티브 앱 키(ID 토큰 aud), 공개키(JWK) 주소·캐시 시간, 어드민 키·연결 끊기 주소
 * 키 2개는 운영 설정에만
 */
@ConfigurationProperties(prefix = "secbrief.auth.kakao")
public record KakaoAuthProperties(String nativeAppKey, String jwkSetUri, Integer jwkCacheMinutes, String adminKey,
                                  String unlinkUri) {

    public boolean hasNativeAppKey() {
        return nativeAppKey != null && !nativeAppKey.isBlank();
    }

    public boolean hasAdminKey() {
        return adminKey != null && !adminKey.isBlank();
    }

    @Override
    public String toString() {
        return "KakaoAuthProperties[hasNativeAppKey=" + hasNativeAppKey() + ", hasAdminKey=" + hasAdminKey() + "]";
    }
}
