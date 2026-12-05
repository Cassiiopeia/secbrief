package kr.suhsaechan.secbrief.common.crypto;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * 한 번 내주는 무작위 비밀값 (32바이트, base64url): 서버는 SHA-256 만 저장 (카카오 로그인 nonce, 푸시 기기 해제 키)
 */
public final class RandomSecret {

    private static final int SECRET_BYTE_COUNT = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private RandomSecret() {
    }

    public static String generate() {
        byte[] randomBytes = new byte[SECRET_BYTE_COUNT];
        SECURE_RANDOM.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    /** 값 > SHA-256 (16진 64자) */
    public static String toSha256Hex(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
