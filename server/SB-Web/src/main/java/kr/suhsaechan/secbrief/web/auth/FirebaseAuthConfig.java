package kr.suhsaechan.secbrief.web.auth;

import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.SecurityContext;
import java.net.MalformedURLException;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 로그인 공개키 출처 빈 2개: Firebase(securetoken), 카카오 (처음 검증 때 받고 캐시, 모르는 kid 면 다시 받음)
 * 테스트는 이 빈(이름 firebaseJwkSource, kakaoJwkSource)을 테스트용 키로 바꿔 끼움
 */
@Configuration
@EnableConfigurationProperties({FirebaseAuthProperties.class, KakaoAuthProperties.class})
public class FirebaseAuthConfig {

    public static final String FIREBASE_JWK_SOURCE_BEAN = "firebaseJwkSource";
    public static final String KAKAO_JWK_SOURCE_BEAN = "kakaoJwkSource";
    // 공개키 받기 실패 시 기다리는 상한
    private static final Duration JWK_REFRESH_TIMEOUT = Duration.ofSeconds(15);

    @Bean(FIREBASE_JWK_SOURCE_BEAN)
    public JWKSource<SecurityContext> firebaseJwkSource(FirebaseAuthProperties properties) throws MalformedURLException {
        return createJwkSource(properties.jwkSetUri(), properties.jwkCacheMinutes());
    }

    @Bean(KAKAO_JWK_SOURCE_BEAN)
    public JWKSource<SecurityContext> kakaoJwkSource(KakaoAuthProperties properties) throws MalformedURLException {
        return createJwkSource(properties.jwkSetUri(), properties.jwkCacheMinutes());
    }

    private static JWKSource<SecurityContext> createJwkSource(String jwkSetUri, int cacheMinutes) throws MalformedURLException {
        return JWKSourceBuilder.<SecurityContext>create(URI.create(jwkSetUri).toURL())
                .cache(Duration.ofMinutes(cacheMinutes).toMillis(), JWK_REFRESH_TIMEOUT.toMillis())
                .build();
    }
}
