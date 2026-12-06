package kr.suhsaechan.secbrief.web.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jwt.JWTClaimsSet;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.function.UnaryOperator;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.web.support.FirebaseTestTokens;
import kr.suhsaechan.secbrief.web.support.KakaoTestTokens;
import org.junit.jupiter.api.Test;

/**
 * 카카오 ID 토큰 검증 (#238): 정상 > 회원번호, 서명·iss·aud·exp·iat·nonce·sub 틀림
 */
class KakaoIdTokenVerifierTest {

    private static final Instant NOW = Instant.parse("2026-12-05T03:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final KakaoIdTokenVerifier verifier = new KakaoIdTokenVerifier(KakaoTestTokens.jwkSource(),
            new KakaoAuthProperties(KakaoTestTokens.APP_KEY, "https://example.invalid/jwks", 60, "", ""),
            new ApiUsageCounter(CLOCK), CLOCK);

    @Test
    void returnsMemberIdOfValidToken() {
        assertThat(verifier.verifyMember(createToken(claims -> claims), KakaoTestTokens.NONCE)).isEqualTo(new KakaoMember("12345", null));
        assertThat(verifier.verifyMember(createToken(claims -> claims.claim("picture", "http://example.com/kakao.jpg")), KakaoTestTokens.NONCE))
                .isEqualTo(new KakaoMember("12345", "https://example.com/kakao.jpg"));
    }

    @Test
    void rejectsWrongClaimsNonceAndSignature() {
        assertRejected(createToken(claims -> claims.issuer("https://accounts.google.com")), KakaoTestTokens.NONCE);
        assertRejected(createToken(claims -> claims.audience("other-app-key")), KakaoTestTokens.NONCE);
        assertRejected(createToken(claims -> claims.expirationTime(Date.from(NOW.minus(Duration.ofMinutes(5))))), KakaoTestTokens.NONCE);
        assertRejected(createToken(claims -> claims.issueTime(Date.from(NOW.plus(Duration.ofMinutes(5))))), KakaoTestTokens.NONCE);
        assertRejected(createToken(claims -> claims.subject("not-a-number")), KakaoTestTokens.NONCE);
        assertRejected(createToken(claims -> claims.claim("nonce", null)), KakaoTestTokens.NONCE);
        assertRejected(createToken(claims -> claims), "other-nonce");
        // 다른 키로 서명한 토큰
        assertRejected(FirebaseTestTokens.createToken("12345", "google.com", NOW), KakaoTestTokens.NONCE);
    }

    private static String createToken(UnaryOperator<JWTClaimsSet.Builder> claimsCustomizer) {
        return KakaoTestTokens.createToken("12345", NOW, claimsCustomizer);
    }

    private void assertRejected(String idToken, String rawNonce) {
        assertThatThrownBy(() -> verifier.verifyMember(idToken, rawNonce))
                .isInstanceOfSatisfying(CustomException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.AUTH_PROVIDER_TOKEN_INVALID));
    }
}
