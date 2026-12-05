package kr.suhsaechan.secbrief.web.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 카카오 로그인 설정 (secbrief.auth.kakao): 네이티브 앱 키(ID 토큰 aud, 운영 설정), 공개키(JWK) 주소, 공개키 캐시 시간
 */
@ConfigurationProperties(prefix = "secbrief.auth.kakao")
public record KakaoAuthProperties(String nativeAppKey, String jwkSetUri, Integer jwkCacheMinutes) {

    public boolean hasNativeAppKey() {
        return nativeAppKey != null && !nativeAppKey.isBlank();
    }

    @Override
    public String toString() {
        return "KakaoAuthProperties[hasNativeAppKey=" + hasNativeAppKey() + "]";
    }
}
