package kr.suhsaechan.secbrief.web.auth;

import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.application.account.SignedInUser;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.account.AccountProvider;
import kr.suhsaechan.secbrief.member.account.ProfileImageUrlPolicy;
import kr.suhsaechan.secbrief.member.account.KakaoFirebaseUid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/**
 * Firebase ID 토큰 검증 (설계 §3.3): 서명(RS256, kid 공개키) > iss·aud(프로젝트 ID)·exp·iat·auth_time·sub > 공급자(Apple·Google·카카오 커스텀 토큰) > 프로필 사진 주소
 * 실패: 토큰 문제 AUTH_TOKEN_INVALID, 그 밖의 공급자 AUTH_PROVIDER_NOT_SUPPORTED (둘 다 ACCOUNT_AUTH_FAILED 로 셈)
 * 검증은 공개키만, 토큰·uid 는 로그에 남기지 않음
 */
@Slf4j
@Component
public class FirebaseIdTokenVerifier {

    // 카카오 커스텀 토큰에 서버가 넣는 클레임
    static final String CLAIM_CUSTOM_PROVIDER = "provider";
    // 카카오 커스텀 토큰에 서버가 넣는 프로필 사진 클레임, Google 은 Firebase 표준 picture (Apple 은 사진 없음)
    static final String CLAIM_CUSTOM_PROFILE_IMAGE_URL = "profileImageUrl";
    private static final String CLAIM_PICTURE = "picture";
    private static final String CLAIM_AUTH_TIME = "auth_time";
    private static final String CLAIM_FIREBASE = "firebase";
    private static final String CLAIM_SIGN_IN_PROVIDER = "sign_in_provider";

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
     * Bearer 토큰 > 로그인 사용자 (uid, 공급자, 프로필 사진)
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
                .filter(foundProvider -> isSupportedCustomToken(foundProvider, jwt))
                .orElseThrow(() -> rejected(ErrorCode.AUTH_PROVIDER_NOT_SUPPORTED, "provider not supported"));
        return new SignedInUser(jwt.getSubject(), provider, findProfileImageUrl(jwt, provider));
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

    private static String findProfileImageUrl(Jwt jwt, AccountProvider provider) {
        return switch (provider) {
            case GOOGLE -> ProfileImageUrlPolicy.toAcceptedUrl(jwt.getClaims().get(CLAIM_PICTURE));
            case KAKAO -> ProfileImageUrlPolicy.toAcceptedUrl(jwt.getClaims().get(CLAIM_CUSTOM_PROFILE_IMAGE_URL));
            case APPLE -> null;
        };
    }

    // 커스텀 토큰은 서버가 만든 카카오 로그인만: claim provider=KAKAO, uid kakao: 접두
    private static boolean isSupportedCustomToken(AccountProvider provider, Jwt jwt) {
        return provider != AccountProvider.KAKAO
                || (AccountProvider.KAKAO.name().equals(jwt.getClaims().get(CLAIM_CUSTOM_PROVIDER))
                && KakaoFirebaseUid.isKakaoUid(jwt.getSubject()));
    }

    private static NimbusJwtDecoder createDecoder(JWKSource<SecurityContext> jwkSource, FirebaseAuthProperties properties,
                                                  Clock clock) {
        return ProviderJwtDecoders.create(jwkSource, properties.toIssuer(), properties.projectId(), clock,
                List.of(jwt -> ProviderJwtDecoders.toResult(
                        ProviderJwtDecoders.isNotInFuture(toInstant(jwt.getClaims().get(CLAIM_AUTH_TIME)), clock), CLAIM_AUTH_TIME)));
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
