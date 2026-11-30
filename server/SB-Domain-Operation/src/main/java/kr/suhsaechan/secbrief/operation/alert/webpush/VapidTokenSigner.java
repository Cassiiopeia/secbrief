package kr.suhsaechan.secbrief.operation.alert.webpush;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;

/**
 * VAPID 인증 헤더 (RFC 8292): ES256 JWT(aud = 구독 주소의 출처, exp, sub) > "vapid t={JWT}, k={공개키}"
 */
public final class VapidTokenSigner {

    // 토큰 유효 시간 (12시간: 푸시 서비스 상한 24시간 안)
    static final Duration TOKEN_VALID_DURATION = Duration.ofHours(12);
    private static final String JWT_HEADER_JSON = "{\"typ\":\"JWT\",\"alg\":\"ES256\"}";
    private static final String SIGNATURE_ALGORITHM = "SHA256withECDSA";
    // ES256 서명 길이 (R 32바이트 || S 32바이트)
    private static final int RAW_SIGNATURE_LENGTH = 64;

    private VapidTokenSigner() {
    }

    /**
     * subject: 연락처 (https 주소 또는 mailto:), 서버 문자열 상수만 넣음 (JSON 이스케이프 없음)
     */
    public static String createAuthorizationHeader(String endpoint, VapidKeyPair keyPair, String subject, Instant now) {
        URI endpointUri = URI.create(endpoint);
        String audience = endpointUri.getScheme() + "://" + endpointUri.getRawAuthority();
        long expiresAtEpochSeconds = now.plus(TOKEN_VALID_DURATION).getEpochSecond();
        String claimsJson = "{\"aud\":\"" + audience + "\",\"exp\":" + expiresAtEpochSeconds + ",\"sub\":\"" + subject + "\"}";
        String signingInput = encodeText(JWT_HEADER_JSON) + "." + encodeText(claimsJson);
        String token = signingInput + "." + WebPushKeyCodec.toBase64Url(sign(signingInput, keyPair));
        return "vapid t=" + token + ", k=" + keyPair.publicKeyBase64Url();
    }

    private static String encodeText(String text) {
        return WebPushKeyCodec.toBase64Url(text.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] sign(String signingInput, VapidKeyPair keyPair) {
        try {
            Signature signature = Signature.getInstance(SIGNATURE_ALGORITHM);
            signature.initSign(keyPair.toPrivateKey());
            signature.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            return toRawSignature(signature.sign());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("vapid signing failed", exception);
        }
    }

    /** JDK 서명(DER: 30 len 02 lenR R 02 lenS S) > JWT 서명(R || S, 각 32바이트) */
    static byte[] toRawSignature(byte[] derSignature) {
        int offset = 2;
        // 길이가 128 이상이면 길이 바이트가 하나 더 붙음 (P-256 에서는 생기지 않지만 방어)
        if ((derSignature[1] & 0x80) != 0) {
            offset += derSignature[1] & 0x7f;
        }
        byte[] rawSignature = new byte[RAW_SIGNATURE_LENGTH];
        int rLength = derSignature[offset + 1];
        byte[] r = Arrays.copyOfRange(derSignature, offset + 2, offset + 2 + rLength);
        offset += 2 + rLength;
        int sLength = derSignature[offset + 1];
        byte[] s = Arrays.copyOfRange(derSignature, offset + 2, offset + 2 + sLength);
        copyRightAligned(r, rawSignature, 0);
        copyRightAligned(s, rawSignature, RAW_SIGNATURE_LENGTH / 2);
        return rawSignature;
    }

    // 앞의 0 바이트(부호)를 떼고 32바이트 칸 오른쪽에 맞춤
    private static void copyRightAligned(byte[] integerBytes, byte[] target, int offset) {
        int half = RAW_SIGNATURE_LENGTH / 2;
        int copyLength = Math.min(integerBytes.length, half);
        System.arraycopy(integerBytes, integerBytes.length - copyLength, target, offset + half - copyLength, copyLength);
    }
}
