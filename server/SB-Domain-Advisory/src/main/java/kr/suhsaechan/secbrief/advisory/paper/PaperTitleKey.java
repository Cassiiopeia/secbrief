package kr.suhsaechan.secbrief.advisory.paper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

/**
 * 논문 제목 정규화 키: 소문자 > 글자·숫자만 > SHA-256 16진수 64자 (#193)
 * 제목만 있는 학회 페이지의 식별자, 출처 사이 같은 논문 병합 기준 (대소문자·문장부호·공백 차이 무시)
 */
public final class PaperTitleKey {

    private PaperTitleKey() {
    }

    public static String of(String title) {
        String normalizedTitle = toNormalizedTitle(title == null ? "" : title);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(normalizedTitle.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            // JDK 기본 제공 알고리즘이라 일어나지 않음
            throw new IllegalStateException(exception);
        }
    }

    // 글자·숫자만 남김 (한글 등 유니코드 글자 포함)
    private static String toNormalizedTitle(String title) {
        StringBuilder normalizedTitle = new StringBuilder(title.length());
        title.toLowerCase(Locale.ROOT).codePoints()
                .filter(Character::isLetterOrDigit)
                .forEach(normalizedTitle::appendCodePoint);
        return normalizedTitle.toString();
    }
}
