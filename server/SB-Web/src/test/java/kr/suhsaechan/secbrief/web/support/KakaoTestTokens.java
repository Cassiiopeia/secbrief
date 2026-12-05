package kr.suhsaechan.secbrief.web.support;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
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
import java.util.function.UnaryOperator;

/**
 * 테스트용 카카오 ID 토큰: 테스트 RSA 키로 서명한 JWT + 그 공개키 출처 (운영 키·비밀값 아님)
 */
public final class KakaoTestTokens {

    public static final String APP_KEY = "test-kakao-native-app-key";
    public static final String NONCE = "test-nonce";
    private static final RSAKey SIGNING_KEY = generateKey();

    private KakaoTestTokens() {
    }

    public static JWKSource<SecurityContext> jwkSource() {
        return new ImmutableJWKSet<>(new JWKSet(SIGNING_KEY.toPublicJWK()));
    }

    /** 정상 토큰 (회원번호, 발급 now) > 클레임을 바꿔 틀린 토큰을 만듦 */
    public static String createToken(String memberId, Instant now, UnaryOperator<JWTClaimsSet.Builder> claimsCustomizer) {
        JWTClaimsSet claims = claimsCustomizer.apply(new JWTClaimsSet.Builder()
                .issuer("https://kauth.kakao.com")
                .audience(APP_KEY)
                .subject(memberId)
                .issueTime(Date.from(now.minusSeconds(10)))
                .expirationTime(Date.from(now.plus(Duration.ofHours(1))))
                .claim("nonce", NONCE)).build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(SIGNING_KEY.getKeyID()).build(), claims);
            jwt.sign(new RSASSASigner(SIGNING_KEY));
            return jwt.serialize();
        } catch (JOSEException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static RSAKey generateKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("test-kakao-key").generate();
        } catch (JOSEException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
