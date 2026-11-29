package kr.suhsaechan.secbrief.operation.alert.webpush;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import org.junit.jupiter.api.Test;

/**
 * 웹 알림 내용 암호화: RFC 8291 부록 A 예시 값과 같은 결과, 크기 상한, 매번 다른 salt
 */
class WebPushPayloadEncryptorTest {

    // RFC 8291 Appendix A
    private static final String PLAINTEXT = "When I grow up, I want to be a watermelon";
    private static final String APPLICATION_SERVER_PRIVATE_KEY = "yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw";
    private static final String APPLICATION_SERVER_PUBLIC_KEY =
            "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8";
    private static final String USER_AGENT_PUBLIC_KEY =
            "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    private static final String AUTH_SECRET = "BTBZMqHH6r4Tts7J_aSIgg";
    private static final String SALT = "DGv6ra1nlYgDCS1FRnbzlw";
    private static final String EXPECTED_BODY = "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN";

    @Test
    void encryptsLikeRfc8291Example() {
        KeyPair applicationServerKeyPair = new KeyPair(
                WebPushKeyCodec.toPublicKey(WebPushKeyCodec.fromBase64Url(APPLICATION_SERVER_PUBLIC_KEY)),
                WebPushKeyCodec.toPrivateKey(WebPushKeyCodec.fromBase64Url(APPLICATION_SERVER_PRIVATE_KEY)));

        byte[] body = WebPushPayloadEncryptor.encrypt(PLAINTEXT.getBytes(StandardCharsets.UTF_8),
                WebPushKeyCodec.fromBase64Url(USER_AGENT_PUBLIC_KEY), WebPushKeyCodec.fromBase64Url(AUTH_SECRET),
                WebPushKeyCodec.fromBase64Url(SALT), applicationServerKeyPair);

        assertThat(WebPushKeyCodec.toBase64Url(body)).isEqualTo(EXPECTED_BODY);
    }

    @Test
    void usesNewSaltEveryTime() {
        byte[] userAgentPublicKey = WebPushKeyCodec.fromBase64Url(USER_AGENT_PUBLIC_KEY);
        byte[] authSecret = WebPushKeyCodec.fromBase64Url(AUTH_SECRET);
        byte[] first = WebPushPayloadEncryptor.encrypt(new byte[] {1}, userAgentPublicKey, authSecret);
        byte[] second = WebPushPayloadEncryptor.encrypt(new byte[] {1}, userAgentPublicKey, authSecret);

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void rejectsPayloadOverOneRecord() {
        byte[] userAgentPublicKey = WebPushKeyCodec.fromBase64Url(USER_AGENT_PUBLIC_KEY);
        byte[] authSecret = WebPushKeyCodec.fromBase64Url(AUTH_SECRET);

        assertThatThrownBy(() -> WebPushPayloadEncryptor.encrypt(
                new byte[WebPushPayloadEncryptor.MAXIMUM_PLAINTEXT_LENGTH + 1], userAgentPublicKey, authSecret))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsKeyThatIsNotOnCurve() {
        byte[] brokenPublicKey = WebPushKeyCodec.fromBase64Url(USER_AGENT_PUBLIC_KEY);
        brokenPublicKey[10] ^= 0x01;

        assertThatThrownBy(() -> WebPushPayloadEncryptor.encrypt(new byte[] {1}, brokenPublicKey,
                WebPushKeyCodec.fromBase64Url(AUTH_SECRET)))
                .isInstanceOf(RuntimeException.class);
    }
}
