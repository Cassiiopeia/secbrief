package kr.suhsaechan.secbrief.common.logging;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 로그 글 민감값 가리기 단일 지점: 쓰기(콘솔·파일)와 관리자 조회·내려받기가 같은 규칙을 씀
 * 대상 6종: Bearer 토큰, Expo 푸시 토큰, AI 키(sk-·AIza), 이름=값 비밀(password·secret·token·api key), JDBC 비밀번호, 이메일
 */
public final class SensitiveLogMasker {

    // 가린 자리 표시
    public static final String MASK = "***";

    // Authorization: Bearer xxx > Bearer ***
    private static final Pattern BEARER_TOKEN = Pattern.compile("(?i)(bearer\\s+)[A-Za-z0-9._~+/=-]{8,}");
    // ExponentPushToken[xxxx] > ExponentPushToken[***]
    private static final Pattern EXPO_PUSH_TOKEN = Pattern.compile("(Expo(?:nent)?PushToken\\[)[^\\]]+(\\])");
    // Anthropic·OpenAI(sk-...), Google(AIza...) 키
    private static final Pattern AI_API_KEY = Pattern.compile("\\b(?:sk-[A-Za-z0-9_-]{16,}|AIza[0-9A-Za-z_-]{20,})");
    // password=xx, "apiKey":"xx", token=xx, pushToken=xx, secret: xx, x-api-key=xx (이름 뒤 구분자 = : 와 따옴표 허용)
    private static final Pattern NAMED_SECRET = Pattern.compile(
            "(?i)(\"?\\b(?:password|passwd|secret|client[_-]?secret|token|access[_-]?token|refresh[_-]?token|push[_-]?token|api[_-]?key|"
                    + "access[_-]?key|secret[_-]?key|x-api-key|authorization)\"?\\s*[=:]\\s*\"?)([^\\s\",;&}]{1,})");
    // JDBC 주소의 password 인자
    private static final Pattern JDBC_PASSWORD = Pattern.compile("(?i)([?&]password=)[^&\\s]+");
    // 이메일: 앞 1글자만 남김 (a***@example.com)
    private static final Pattern EMAIL = Pattern.compile("\\b([A-Za-z0-9])[A-Za-z0-9._%+-]*(@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})\\b");

    private static final List<MaskRule> MASK_RULES = List.of(
            new MaskRule(BEARER_TOKEN, "$1" + MASK),
            new MaskRule(EXPO_PUSH_TOKEN, "$1" + MASK + "$2"),
            new MaskRule(AI_API_KEY, MASK),
            new MaskRule(JDBC_PASSWORD, "$1" + MASK),
            new MaskRule(NAMED_SECRET, "$1" + MASK),
            new MaskRule(EMAIL, "$1" + MASK + "$2"));

    private SensitiveLogMasker() {
    }

    /**
     * 로그 글 > 민감값 가린 글 (null·빈 글은 그대로)
     */
    public static String mask(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String maskedText = text;
        for (MaskRule maskRule : MASK_RULES) {
            maskedText = maskRule.apply(maskedText);
        }
        return maskedText;
    }

    private record MaskRule(Pattern pattern, String replacement) {
        String apply(String text) {
            Matcher matcher = pattern.matcher(text);
            return matcher.find() ? matcher.replaceAll(replacement) : text;
        }
    }
}
