package kr.suhsaechan.secbrief.application.feedback;

import java.util.regex.Pattern;

/**
 * 서버 쪽 한 번 더 가리기 (앱이 이미 가림): 푸시 토큰, 이메일, Bearer 토큰 모양 > 가림 표시
 * 가림 표시에 따옴표·역슬래시가 없어 JSON 글자 안에 그대로 바꿔 넣어도 형식이 깨지지 않음
 */
public final class FeedbackSensitiveTextMasker {

    // Expo 푸시 토큰 (예: ExponentPushToken[xxxx])
    private static final Pattern EXPO_PUSH_TOKEN = Pattern.compile("Expo(nent)?PushToken\\[[^\\]]*\\]");
    private static final Pattern EMAIL_ADDRESS = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern BEARER_TOKEN = Pattern.compile("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+");
    static final String MASKED_PUSH_TOKEN = "ExponentPushToken[masked]";
    static final String MASKED_EMAIL = "[email masked]";
    static final String MASKED_BEARER = "Bearer [masked]";

    private FeedbackSensitiveTextMasker() {
    }

    public static String mask(String text) {
        String maskedText = EXPO_PUSH_TOKEN.matcher(text).replaceAll(MASKED_PUSH_TOKEN);
        maskedText = EMAIL_ADDRESS.matcher(maskedText).replaceAll(MASKED_EMAIL);
        return BEARER_TOKEN.matcher(maskedText).replaceAll(MASKED_BEARER);
    }
}
