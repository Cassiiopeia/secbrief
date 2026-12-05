package kr.suhsaechan.secbrief.web.auth;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * 로그인 ID 토큰 공통 검사 (Firebase, 카카오): RS256·kid 서명 > exp·iss·aud·sub·iat > 공급자별 추가 검사
 */
final class ProviderJwtDecoders {

    // 기기·서버 시계 차이 허용 (exp·iat)
    static final Duration CLOCK_SKEW = Duration.ofSeconds(60);
    private static final String INVALID_TOKEN_ERROR = "invalid_token";

    private ProviderJwtDecoders() {
    }

    // 시각 검사는 주입한 Clock (Nimbus 자체 시각 검사는 끔)
    static NimbusJwtDecoder create(JWKSource<SecurityContext> jwkSource, String issuer, String audience, Clock clock,
                                   List<OAuth2TokenValidator<Jwt>> additionalValidators) {
        DefaultJWTProcessor<SecurityContext> jwtProcessor = new DefaultJWTProcessor<>();
        jwtProcessor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, jwkSource));
        jwtProcessor.setJWTClaimsSetVerifier((claims, context) -> {
        });
        NimbusJwtDecoder decoder = new NimbusJwtDecoder(jwtProcessor);
        JwtTimestampValidator timestampValidator = new JwtTimestampValidator(CLOCK_SKEW);
        timestampValidator.setClock(clock);
        List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>(List.of(
                timestampValidator,
                new JwtIssuerValidator(issuer),
                jwt -> toResult(jwt.getAudience() != null && jwt.getAudience().contains(audience), "aud"),
                jwt -> toResult(jwt.getSubject() != null && !jwt.getSubject().isBlank(), "sub"),
                jwt -> toResult(isNotInFuture(jwt.getIssuedAt(), clock), "iat")));
        validators.addAll(additionalValidators);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validators));
        return decoder;
    }

    static OAuth2TokenValidatorResult toResult(boolean isValid, String claimName) {
        return isValid ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error(INVALID_TOKEN_ERROR, claimName + " invalid", null));
    }

    // 값이 있고 지금(+ 허용 차이)보다 늦지 않음
    static boolean isNotInFuture(Instant claimTime, Clock clock) {
        return claimTime != null && !claimTime.isAfter(clock.instant().plus(CLOCK_SKEW));
    }
}
