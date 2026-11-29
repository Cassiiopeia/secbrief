package kr.suhsaechan.secbrief.operation.alert.webpush;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.Signature;
import java.time.Instant;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/**
 * VAPID 인증 헤더: 형식(vapid t=, k=), aud = 구독 주소 출처, exp, 서명이 공개키로 검증됨, 저장 값 왕복
 */
class VapidTokenSignerTest {

    private static final String ENDPOINT = "https://fcm.googleapis.com/fcm/send/abc:def";
    private static final String SUBJECT = "https://cassiiopeia.github.io/secbrief/support.html";
    private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");

    @Test
    void createsVerifiableToken() throws Exception {
        VapidKeyPair keyPair = VapidKeyPair.generate();

        String header = VapidTokenSigner.createAuthorizationHeader(ENDPOINT, keyPair, SUBJECT, NOW);

        assertThat(header).startsWith("vapid t=").endsWith(", k=" + keyPair.publicKeyBase64Url());
        String token = header.substring("vapid t=".length(), header.indexOf(", k="));
        String[] parts = token.split("\\.");
        String claims = new String(WebPushKeyCodec.fromBase64Url(parts[1]), StandardCharsets.UTF_8);
        assertThat(claims).contains("\"aud\":\"https://fcm.googleapis.com\"")
                .contains("\"exp\":" + NOW.plus(VapidTokenSigner.TOKEN_VALID_DURATION).getEpochSecond())
                .contains("\"sub\":\"" + SUBJECT + "\"");

        Signature verifier = Signature.getInstance("SHA256withECDSA");
        verifier.initVerify(keyPair.toPublicKey());
        verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(verifier.verify(toDerSignature(WebPushKeyCodec.fromBase64Url(parts[2])))).isTrue();
    }

    @Test
    void storedValueRoundTrips() {
        VapidKeyPair keyPair = VapidKeyPair.generate();

        assertThat(VapidKeyPair.fromStoredValue(keyPair.toStoredValue())).isEqualTo(keyPair);
        assertThat(keyPair.toString()).doesNotContain(keyPair.privateKeyBase64Url());
        assertThatThrownBy(() -> VapidKeyPair.fromStoredValue("broken")).isInstanceOf(IllegalArgumentException.class);
    }

    // R || S > DER (검증용)
    private static byte[] toDerSignature(byte[] rawSignature) {
        byte[] r = new BigInteger(1, Arrays.copyOfRange(rawSignature, 0, 32)).toByteArray();
        byte[] s = new BigInteger(1, Arrays.copyOfRange(rawSignature, 32, 64)).toByteArray();
        byte[] der = new byte[6 + r.length + s.length];
        der[0] = 0x30;
        der[1] = (byte) (4 + r.length + s.length);
        der[2] = 0x02;
        der[3] = (byte) r.length;
        System.arraycopy(r, 0, der, 4, r.length);
        der[4 + r.length] = 0x02;
        der[5 + r.length] = (byte) s.length;
        System.arraycopy(s, 0, der, 6 + r.length, s.length);
        return der;
    }
}
