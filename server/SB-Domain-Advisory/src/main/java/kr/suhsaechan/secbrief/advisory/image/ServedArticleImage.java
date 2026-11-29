package kr.suhsaechan.secbrief.advisory.image;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 내려줄 기사 이미지: JPEG 바이트 + ETag (내용 SHA-256 앞 32자, 큰따옴표 포함)
 */
public record ServedArticleImage(byte[] jpegBytes, String entityTag) {

    // ETag 에 쓰는 해시 앞부분 길이 (16진 32자 = 128비트)
    private static final int ENTITY_TAG_HASH_LENGTH = 32;

    public static ServedArticleImage of(byte[] jpegBytes) {
        return new ServedArticleImage(jpegBytes, "\"" + toContentHash(jpegBytes) + "\"");
    }

    private static String toContentHash(byte[] jpegBytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(jpegBytes);
            return HexFormat.of().formatHex(digest).substring(0, ENTITY_TAG_HASH_LENGTH);
        } catch (NoSuchAlgorithmException exception) {
            // SHA-256 은 모든 JVM 필수 알고리즘이라 일어나지 않음
            throw new IllegalStateException(exception);
        }
    }
}
