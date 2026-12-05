package kr.suhsaechan.secbrief.common.installation;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * 앱 설치 id 공통 규칙: 모양 확인, SHA-256 16진수 해시 (원문은 저장하지 않음)
 * 의견 보내기(#149)·좋아요 주인(#127)이 같은 해시를 씀 (같은 기기 = 같은 값)
 */
public final class InstallationIdHasher {

    // 설치 id: 앱이 만든 임의 값 (UUID 모양 포함 영숫자·-, 8~64자)
    private static final Pattern INSTALLATION_ID_PATTERN = Pattern.compile("[A-Za-z0-9-]{8,64}");

    private InstallationIdHasher() {
    }

    public static boolean isValidInstallationId(String installationId) {
        return installationId != null && INSTALLATION_ID_PATTERN.matcher(installationId).matches();
    }

    /**
     * 설치 id > SHA-256 16진수 64자 (모양 확인은 호출부가 isValidInstallationId 로 먼저)
     */
    public static String toHash(String installationId) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(installationId.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            // 자바 표준 알고리즘이라 일어나지 않음
            throw new IllegalStateException(exception);
        }
    }
}
