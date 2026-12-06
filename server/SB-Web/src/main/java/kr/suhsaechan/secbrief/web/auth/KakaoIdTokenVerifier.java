package kr.suhsaechan.secbrief.web.auth;

import kr.suhsaechan.secbrief.member.account.ProfileImageUrlPolicy;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.time.Clock;
import java.util.List;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/**
 * 카카오 ID 토큰(OIDC) 검증: 서명(RS256, kid) > iss·aud(네이티브 앱 키)·exp·iat > nonce(앱이 만든 값) > 회원번호(sub, 숫자) > 프로필 사진(picture)
 * 실패 AUTH_PROVIDER_TOKEN_INVALID (401). 토큰·회원번호·nonce 는 로그에 남기지 않음
 */
@Slf4j
@Component
public class KakaoIdTokenVerifier {

    static final String ISSUER = "https://kauth.kakao.com";
    private static final String CLAIM_NONCE = "nonce";
    // 프로필 사진 (동의 항목 profile_image 를 고른 회원만)
    private static final String CLAIM_PICTURE = "picture";
    // 카카오 회원번호
    private static final Pattern MEMBER_ID_PATTERN = Pattern.compile("\\d{1,19}");

    private final NimbusJwtDecoder jwtDecoder;
    private final ApiUsageCounter apiUsageCounter;

    public KakaoIdTokenVerifier(@Qualifier(FirebaseAuthConfig.KAKAO_JWK_SOURCE_BEAN) JWKSource<SecurityContext> jwkSource,
                                KakaoAuthProperties properties, ApiUsageCounter apiUsageCounter, Clock clock) {
        this.apiUsageCounter = apiUsageCounter;
        // 앱 키가 비면 부르기 전에 AUTH_PROVIDER_DISABLED 로 막힘
        this.jwtDecoder = ProviderJwtDecoders.create(jwkSource, ISSUER, properties.nativeAppKey(), clock, List.of());
    }

    /** ID 토큰 + 앱이 로그인에 쓴 nonce > 카카오 회원 (회원번호, 프로필 사진) */
    public KakaoMember verifyMember(String idToken, String rawNonce) {
        Jwt jwt;
        try {
            jwt = jwtDecoder.decode(idToken);
        } catch (JwtException exception) {
            throw rejected(exception.getClass().getSimpleName());
        }
        if (!rawNonce.equals(jwt.getClaims().get(CLAIM_NONCE))) {
            throw rejected("nonce mismatch");
        }
        if (!MEMBER_ID_PATTERN.matcher(jwt.getSubject()).matches()) {
            throw rejected("sub invalid");
        }
        return new KakaoMember(jwt.getSubject(), ProfileImageUrlPolicy.toAcceptedUrl(jwt.getClaims().get(CLAIM_PICTURE)));
    }

    private CustomException rejected(String reason) {
        apiUsageCounter.increment(ApiUsageGroup.ACCOUNT_KAKAO_TOKEN_REJECTED);
        log.info("[auth kakao] rejected 401 : reason={}", reason);
        return new CustomException(ErrorCode.AUTH_PROVIDER_TOKEN_INVALID, reason);
    }
}
