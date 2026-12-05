package kr.suhsaechan.secbrief.web.auth;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.application.account.SignedInUser;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.account.AccountProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/**
 * Firebase ID 토큰 검증 (설계 §3.3): 서명(RS256, kid 공개키) > iss·aud(프로젝트 ID)·exp·iat·auth_time·sub > 공급자(Apple·Google)
 * 실패: 토큰 문제 AUTH_TOKEN_INVALID, 그 밖의 공급자 AUTH_PROVIDER_NOT_SUPPORTED (둘 다 ACCOUNT_AUTH_FAILED 로 셈)
 * 비밀값 없음 (공개키만), 토큰·uid 는 로그에 남기지 않음
 */
@Slf4j
@Component
public class FirebaseIdTokenVerifier {

    // 기기·서버 시계 차이 허용 (exp·iat·auth_time)
    static final Duration CLOCK_SKEW = Duration.ofSeconds(60);
    private static final String CLAIM_AUTH_TIME = "auth_time";
    private static final String CLAIM_FIREBASE = "firebase";
    private static final String CLAIM_SIGN_IN_PROVIDER = "sign_in_provider";
    private static final String INVALID_TOKEN_ERROR = "invalid_token";

    private final NimbusJwtDecoder jwtDecoder;
    private final FirebaseAuthProperties properties;
    private final ApiUsageCounter apiUsageCounter;

    public FirebaseIdTokenVerifier(@Qualifier(FirebaseAuthConfig.FIREBASE_JWK_SOURCE_BEAN) JWKSource<SecurityContext> jwkSource,
                                   FirebaseAuthProperties properties, ApiUsageCounter apiUsageCounter, Clock clock) {
        this.properties = properties;
        this.apiUsageCounter = apiUsageCounter;
        this.jwtDecoder = createDecoder(jwkSource, properties, clock);
        if (!properties.hasProjectId()) {
            log.warn("[firebase auth] project id missing : every sign-in token will be rejected");
        }
    }

    /**
     * Bearer 토큰 > 로그인 사용자 (uid, 공급자)
     */
    public SignedInUser verify(String idToken) {
        if (!properties.hasProjectId()) {
            throw rejected(ErrorCode.AUTH_TOKEN_INVALID, "project id missing");
        }
        Jwt jwt;
        try {
            jwt = jwtDecoder.decode(idToken);
        } catch (JwtException exception) {
            throw rejected(ErrorCode.AUTH_TOKEN_INVALID, exception.getClass().getSimpleName());
        }
        String signInProvider = findSignInProvider(jwt);
        AccountProvider provider = AccountProvider.fromFirebaseSignInProvider(signInProvider)
                .orElseThrow(() -> rejected(ErrorCode.AUTH_PROVIDER_NOT_SUPPORTED, "provider not supported"));
        return new SignedInUser(jwt.getSubject(), provider);
    }

    private CustomException rejected(ErrorCode errorCode, String reason) {
        apiUsageCounter.increment(ApiUsageGroup.ACCOUNT_AUTH_FAILED);
        log.info("[firebase auth] rejected {} : {}", errorCode.getStatus().value(), reason);
        return new CustomException(errorCode, reason);
    }

    // firebase.sign_in_provider (없으면 null > 지원 안 함)
    private static String findSignInProvider(Jwt jwt) {
        Object firebaseClaim = jwt.getClaims().get(CLAIM_FIREBASE);
        if (firebaseClaim instanceof Map<?, ?> firebaseClaims && firebaseClaims.get(CLAIM_SIGN_IN_PROVIDER) instanceof String provider) {
            return provider;
        }
        return null;
    }

    // RS256 만, 서명키는 kid 로 고름, 시각 검사는 주입한 Clock (Nimbus 자체 시각 검사는 끔)
    private static NimbusJwtDecoder createDecoder(JWKSource<SecurityContext> jwkSource, FirebaseAuthProperties properties,
                                                  Clock clock) {
        DefaultJWTProcessor<SecurityContext> jwtProcessor = new DefaultJWTProcessor<>();
        jwtProcessor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, jwkSource));
        jwtProcessor.setJWTClaimsSetVerifier((claims, context) -> {
        });
        NimbusJwtDecoder decoder = new NimbusJwtDecoder(jwtProcessor);
        JwtTimestampValidator timestampValidator = new JwtTimestampValidator(CLOCK_SKEW);
        timestampValidator.setClock(clock);
        List<OAuth2TokenValidator<Jwt>> validators = List.of(
                timestampValidator,
                new JwtIssuerValidator(properties.toIssuer()),
                jwt -> isValid(jwt.getAudience() != null && jwt.getAudience().contains(properties.projectId()), "aud"),
                jwt -> isValid(jwt.getSubject() != null && !jwt.getSubject().isBlank(), "sub"),
                jwt -> isValid(isNotInFuture(jwt.getIssuedAt(), clock), "iat"),
                jwt -> isValid(isNotInFuture(toInstant(jwt.getClaims().get(CLAIM_AUTH_TIME)), clock), CLAIM_AUTH_TIME));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validators));
        return decoder;
    }

    private static OAuth2TokenValidatorResult isValid(boolean isValid, String claimName) {
        return isValid ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error(INVALID_TOKEN_ERROR, claimName + " invalid", null));
    }

    // 값이 있고 지금(+ 허용 차이)보다 늦지 않음
    private static boolean isNotInFuture(Instant claimTime, Clock clock) {
        return claimTime != null && !claimTime.isAfter(clock.instant().plus(CLOCK_SKEW));
    }

    // auth_time 은 초 단위 숫자 (Spring 이 Instant 로 바꾸지 않는 클레임)
    private static Instant toInstant(Object claimValue) {
        if (claimValue instanceof Instant instant) {
            return instant;
        }
        if (claimValue instanceof Number epochSeconds) {
            return Instant.ofEpochSecond(epochSeconds.longValue());
        }
        return null;
    }
}
