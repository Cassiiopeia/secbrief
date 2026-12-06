package kr.suhsaechan.secbrief.web.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jwt.JWTClaimsSet;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Map;
import java.util.function.UnaryOperator;
import kr.suhsaechan.secbrief.application.account.SignedInUser;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.account.AccountProvider;
import kr.suhsaechan.secbrief.web.support.FirebaseTestTokens;
import org.junit.jupiter.api.Test;

/**
 * Firebase ID 토큰 검증 (#127): 테스트 RSA 키로 서명한 JWT — 정상(Google·Apple), 서명·알고리즘·iss·aud·exp·iat·auth_time·sub·공급자 틀림, 카카오 커스텀 토큰, 프로젝트 ID 없음
 */
class FirebaseIdTokenVerifierTest {

    private static final Instant NOW = Instant.parse("2026-12-01T03:00:00Z");
    private static final String UID = "firebase-test-uid";
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final FirebaseIdTokenVerifier verifier = createVerifier(FirebaseTestTokens.PROJECT_ID);

    @Test
    void acceptsGoogleAndAppleTokensAndKeepsOnlyUidAndProvider() {
        assertThat(verifier.verify(FirebaseTestTokens.createToken(UID, "google.com", NOW)))
                .isEqualTo(new SignedInUser(UID, AccountProvider.GOOGLE, null));
        assertThat(verifier.verify(FirebaseTestTokens.createToken(UID, "apple.com", NOW)))
                .isEqualTo(new SignedInUser(UID, AccountProvider.APPLE, null));
    }

    @Test
    void acceptsOnlyKakaoCustomTokensMadeByThisServer() {
        assertThat(verifier.verify(FirebaseTestTokens.createToken("kakao:12345", "custom", NOW,
                claims -> claims.claim("provider", "KAKAO"))))
                .isEqualTo(new SignedInUser("kakao:12345", AccountProvider.KAKAO, null));
        // provider 클레임 없음, kakao: 접두 아닌 uid
        assertNotSupported(FirebaseTestTokens.createToken("kakao:12345", "custom", NOW));
        assertNotSupported(FirebaseTestTokens.createToken(UID, "custom", NOW, claims -> claims.claim("provider", "KAKAO")));
    }

    @Test
    void keepsProfileImageUrlOfGoogleAndKakaoButNotApple() {
        String picture = "http://example.com/photo.jpg";
        assertThat(verifier.verify(FirebaseTestTokens.createToken(UID, "google.com", NOW, claims -> claims.claim("picture", picture)))
                .profileImageUrl()).isEqualTo("https://example.com/photo.jpg");
        assertThat(verifier.verify(FirebaseTestTokens.createToken("kakao:12345", "custom", NOW,
                claims -> claims.claim("provider", "KAKAO").claim("profileImageUrl", picture)))
                .profileImageUrl()).isEqualTo("https://example.com/photo.jpg");
        assertThat(verifier.verify(FirebaseTestTokens.createToken(UID, "apple.com", NOW, claims -> claims.claim("picture", picture)))
                .profileImageUrl()).isNull();
    }

    @Test
    void rejectsWrongSignatureAndAlgorithm() {
        assertInvalid(FirebaseTestTokens.createTokenSignedByUnknownKey(UID, NOW));
        assertInvalid(FirebaseTestTokens.createHmacToken(UID, NOW));
        assertInvalid("not-a-jwt");
    }

    @Test
    void rejectsWrongIssuerAudienceAndSubject() {
        assertInvalid(withClaims(claims -> claims.issuer("https://securetoken.google.com/other-project")));
        assertInvalid(withClaims(claims -> claims.issuer("https://accounts.google.com")));
        assertInvalid(withClaims(claims -> claims.audience("other-project")));
        assertInvalid(withClaims(claims -> claims.subject("")));
    }

    @Test
    void rejectsExpiredAndFutureTimes() {
        assertInvalid(withClaims(claims -> claims.issueTime(Date.from(NOW.minus(Duration.ofHours(1))))
                .expirationTime(Date.from(NOW.minus(Duration.ofMinutes(5))))));
        assertInvalid(withClaims(claims -> claims.issueTime(Date.from(NOW.plus(Duration.ofMinutes(5))))));
        assertInvalid(withClaims(claims -> claims.claim("auth_time", NOW.plus(Duration.ofMinutes(5)).getEpochSecond())));
        assertInvalid(withClaims(claims -> claims.claim("auth_time", null)));
        // 시계 차이 60초 안은 받음
        assertThat(verifier.verify(FirebaseTestTokens.createToken(UID, "google.com", NOW,
                claims -> claims.issueTime(Date.from(NOW.minus(Duration.ofHours(1))))
                        .expirationTime(Date.from(NOW.minusSeconds(30)))))).isNotNull();
    }

    @Test
    void rejectsUnsupportedProviderWithItsOwnCode() {
        assertThatThrownBy(() -> verifier.verify(FirebaseTestTokens.createToken(UID, "password", NOW)))
                .isInstanceOfSatisfying(CustomException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.AUTH_PROVIDER_NOT_SUPPORTED));
        assertThatThrownBy(() -> verifier.verify(withClaims(claims -> claims.claim("firebase", Map.of()))))
                .isInstanceOfSatisfying(CustomException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.AUTH_PROVIDER_NOT_SUPPORTED));
    }

    @Test
    void rejectsEveryTokenWhenProjectIdIsMissing() {
        FirebaseIdTokenVerifier verifierWithoutProject = createVerifier("");

        assertThatThrownBy(() -> verifierWithoutProject.verify(FirebaseTestTokens.createToken(UID, "google.com", NOW)))
                .isInstanceOfSatisfying(CustomException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.AUTH_TOKEN_INVALID));
    }

    private void assertNotSupported(String token) {
        assertThatThrownBy(() -> verifier.verify(token))
                .isInstanceOfSatisfying(CustomException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.AUTH_PROVIDER_NOT_SUPPORTED));
    }

    private void assertInvalid(String token) {
        assertThatThrownBy(() -> verifier.verify(token))
                .isInstanceOfSatisfying(CustomException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.AUTH_TOKEN_INVALID));
    }

    private static String withClaims(UnaryOperator<JWTClaimsSet.Builder> claimsCustomizer) {
        return FirebaseTestTokens.createToken(UID, "google.com", NOW, claimsCustomizer);
    }

    private static FirebaseIdTokenVerifier createVerifier(String projectId) {
        return new FirebaseIdTokenVerifier(FirebaseTestTokens.jwkSource(),
                new FirebaseAuthProperties(projectId, "https://example.invalid/jwks", 60, ""),
                new ApiUsageCounter(CLOCK), CLOCK);
    }
}
