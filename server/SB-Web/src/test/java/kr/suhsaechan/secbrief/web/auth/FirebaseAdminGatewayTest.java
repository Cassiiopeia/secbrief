package kr.suhsaechan.secbrief.web.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Firebase Admin 창구 (#238): 생성한 테스트 서비스 계정으로 커스텀 토큰 모양 확인(통신 없음), 서비스 계정 없음·깨짐은 꺼짐
 */
class FirebaseAdminGatewayTest {

    private static final KakaoAuthProperties KAKAO = new KakaoAuthProperties("app-key", "https://example.invalid/jwks", 60, "", "");

    @Test
    void createsCustomTokenWithKakaoUidAndProviderClaim() throws Exception {
        FirebaseAdminGateway gateway = new FirebaseAdminGateway(properties(createServiceAccountJson()), KAKAO);

        SignedJWT customToken = SignedJWT.parse(gateway.createKakaoCustomToken(new KakaoMember("12345", null)));

        assertThat(gateway.isKakaoLoginConfigured()).isTrue();
        assertThat(customToken.getJWTClaimsSet().getStringClaim("uid")).isEqualTo("kakao:12345");
        assertThat(customToken.getJWTClaimsSet().getJSONObjectClaim("claims")).isEqualTo(Map.of("provider", "KAKAO"));
        assertThat(SignedJWT.parse(gateway.createKakaoCustomToken(new KakaoMember("12345", "https://example.com/kakao.jpg")))
                .getJWTClaimsSet().getJSONObjectClaim("claims"))
                .isEqualTo(Map.of("provider", "KAKAO", "profileImageUrl", "https://example.com/kakao.jpg"));
        gateway.destroy();
    }

    @Test
    void limitsFirebaseCallTime() throws Exception {
        FirebaseAdminGateway gateway = new FirebaseAdminGateway(properties(createServiceAccountJson()), KAKAO);

        assertThat(gateway.findOptions()).hasValueSatisfying(options -> {
            assertThat(options.getConnectTimeout()).isEqualTo(FirebaseAdminGateway.CALL_TIMEOUT_MILLISECONDS);
            assertThat(options.getReadTimeout()).isEqualTo(FirebaseAdminGateway.CALL_TIMEOUT_MILLISECONDS);
        });
        gateway.destroy();
    }

    @Test
    void staysOffWithoutReadableServiceAccount() {
        assertThat(new FirebaseAdminGateway(properties(""), KAKAO).isConfigured()).isFalse();
        assertThat(new FirebaseAdminGateway(properties("bm90LWpzb24="), KAKAO).isKakaoLoginConfigured()).isFalse();
    }

    private static FirebaseAuthProperties properties(String serviceAccountJson) {
        return new FirebaseAuthProperties("test-project", "https://example.invalid/jwks", 60, serviceAccountJson);
    }

    // 테스트 때마다 만드는 RSA 키로 서비스 계정 모양 JSON (base64)
    private static String createServiceAccountJson() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        String privateKey = "-----BEGIN PRIVATE KEY-----\\n"
                + Base64.getEncoder().encodeToString(generator.generateKeyPair().getPrivate().getEncoded())
                + "\\n-----END PRIVATE KEY-----\\n";
        String json = """
                {"type":"service_account","project_id":"test-project","private_key_id":"test","private_key":"%s",
                 "client_email":"tester@test-project.iam.gserviceaccount.com","client_id":"1",
                 "token_uri":"https://oauth2.googleapis.com/token"}
                """.formatted(privateKey);
        return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}
