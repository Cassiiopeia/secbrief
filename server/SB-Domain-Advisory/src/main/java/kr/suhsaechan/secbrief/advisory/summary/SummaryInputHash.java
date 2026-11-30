package kr.suhsaechan.secbrief.advisory.summary;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * 요약 입력 해시: 공백·줄바꿈·제어문자 묶음을 한 칸으로 > 앞뒤 공백 제거 > SHA-256 16진수 64자
 * 공백만 바뀐 원문 설명(NVD 표본 10회 중 2회)은 같은 해시라 다시 요약하지 않음
 */
public final class SummaryInputHash {

    // 해시 앞 정리 대상: 공백·줄바꿈·NBSP·제어문자 묶음
    private static final Pattern WHITESPACE_OR_CONTROL_RUN = Pattern.compile("[\\s\\u00A0\\p{Cc}]+");

    private SummaryInputHash() {
    }

    /** 입력 > 해시 (null·빈 글은 null) */
    public static String of(String summaryInput) {
        if (summaryInput == null) {
            return null;
        }
        String normalizedInput = WHITESPACE_OR_CONTROL_RUN.matcher(summaryInput).replaceAll(" ").strip();
        if (normalizedInput.isEmpty()) {
            return null;
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(normalizedInput.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            // JDK 기본 제공 알고리즘이라 일어나지 않음
            throw new IllegalStateException("sha-256 is not available", exception);
        }
    }
}
