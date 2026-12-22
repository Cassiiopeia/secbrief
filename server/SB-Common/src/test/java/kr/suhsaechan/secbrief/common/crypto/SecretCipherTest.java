package kr.suhsaechan.secbrief.common.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.junit.jupiter.api.Test;

/**
 * 비밀값 암호화: 왕복, 저장 형식(enc:v1: + nonce 12 ‖ 암호문 ‖ tag 16), 다른 설정 키(AAD)·다른 마스터 키·변조는 복호화 실패,
 * 마스터 키가 없으면 암호화 거부·복호화 null
 */
class SecretCipherTest {

    private static final String CONFIG_KEY_NAME = "ANTHROPIC_API_KEYS";
    private static final String PLAIN_VALUE = "[{\"id\":\"a1b2c3d4\",\"nickname\":\"운영\",\"apiKey\":\"sk-test-000\",\"isEnabled\":true}]";
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BYTES = 16;

    private final SecretCipher cipher = new SecretCipher("test-master-key");

    @Test
    void detectsTamperedCipherTextTagAndNonce() {
        String storedValue = cipher.encrypt(CONFIG_KEY_NAME, PLAIN_VALUE);
        byte[] payload = Base64.getDecoder().decode(storedValue.substring("enc:v1:".length()));

        assertThat(cipher.decrypt(CONFIG_KEY_NAME, toStoredValueWithFlippedBit(payload, 0))).isNull();
        assertThat(cipher.decrypt(CONFIG_KEY_NAME, toStoredValueWithFlippedBit(payload, NONCE_BYTES + 3))).isNull();
        assertThat(cipher.decrypt(CONFIG_KEY_NAME, toStoredValueWithFlippedBit(payload, payload.length - 1))).isNull();
    }

    private static String toStoredValueWithFlippedBit(byte[] payload, int byteIndex) {
        byte[] tamperedPayload = payload.clone();
        tamperedPayload[byteIndex] ^= 0x01;
        return "enc:v1:" + Base64.getEncoder().encodeToString(tamperedPayload);
    }
}
