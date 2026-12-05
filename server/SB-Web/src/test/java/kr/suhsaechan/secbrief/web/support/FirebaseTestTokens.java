package kr.suhsaechan.secbrief.web.support;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * 테스트용 Firebase ID 토큰: 테스트 RSA 키(kid test-firebase-key)로 서명한 JWT + 그 공개키 출처 (운영 키·비밀값 아님)
 * 기본 클레임은 application.yml 프로젝트 ID 기준 정상 토큰, 클레임·헤더를 바꿔 틀린 토큰을 만듦
 */
public final class FirebaseTestTokens {

    public static final String PROJECT_ID = "secbrief-515308";
    public static final String KEY_ID = "test-firebase-key";
    private static final RSAKey SIGNING_KEY = generateKey(KEY_ID);
    // 공개키 목록에 없는 키 (서명 위조 확인용)
    private static final RSAKey UNKNOWN_KEY = generateKey(KEY_ID);

    private FirebaseTestTokens() {
    }

    /** 공개키 출처 (서명 키의 공개 부분만) */
    public static JWKSource<SecurityContext> jwkSource() {
        return new ImmutableJWKSet<>(new JWKSet(SIGNING_KEY.toPublicJWK()));
    }

    /** 정상 토큰 (uid, 공급자 google.com·apple.com, 발급 now) */
    public static String createToken(String uid, String signInProvider, Instant now) {
        return createToken(uid, signInProvider, now, claims -> claims);
    }

    /** 클레임을 바꾼 토큰 */
    public static String createToken(String uid, String signInProvider, Instant now,
                                     UnaryOperator<JWTClaimsSet.Builder> claimsCustomizer) {
        return sign(claimsCustomizer.apply(defaultClaims(uid, signInProvider, now)).build(), SIGNING_KEY);
    }

    /** 목록에 없는 키로 서명한 토큰 (같은 kid) */
    public static String createTokenSignedByUnknownKey(String uid, Instant now) {
        return sign(defaultClaims(uid, "google.com", now).build(), UNKNOWN_KEY);
    }

    /** HS256 으로 서명한 토큰 (RS256 만 받음) */
    public static String createHmacToken(String uid, Instant now) {
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.HS256).keyID(KEY_ID).build(),
                    defaultClaims(uid, "google.com", now).build());
            jwt.sign(new MACSigner("test-only-hmac-secret-that-is-at-least-32-bytes"));
            return jwt.serialize();
        } catch (JOSEException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static JWTClaimsSet.Builder defaultClaims(String uid, String signInProvider, Instant now) {
        return new JWTClaimsSet.Builder()
                .issuer("https://securetoken.google.com/" + PROJECT_ID)
                .audience(PROJECT_ID)
                .subject(uid)
                .issueTime(Date.from(now.minusSeconds(10)))
                .expirationTime(Date.from(now.plus(Duration.ofHours(1))))
                .claim("auth_time", now.minusSeconds(20).getEpochSecond())
                .claim("email", "should-be-ignored@example.com")
                .claim("firebase", Map.of("sign_in_provider", signInProvider));
    }

    private static String sign(JWTClaimsSet claims, RSAKey key) {
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID())
                    .type(JOSEObjectType.JWT).build(), claims);
            jwt.sign(new RSASSASigner(key));
            return jwt.serialize();
        } catch (JOSEException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static RSAKey generateKey(String keyId) {
        try {
            return new RSAKeyGenerator(2048).keyID(keyId).generate();
        } catch (JOSEException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
