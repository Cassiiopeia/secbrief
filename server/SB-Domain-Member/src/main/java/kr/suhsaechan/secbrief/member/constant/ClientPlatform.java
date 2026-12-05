package kr.suhsaechan.secbrief.member.constant;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * 앱 실행 플랫폼 3개 (이름이 그대로 API 값·DB 값, #127): 앱 Platform.OS 대문자
 * 푸시를 받는 플랫폼은 PushPlatform (웹 없음)
 */
public enum ClientPlatform {
    ANDROID,
    IOS,
    WEB;

    /** 글자 > 플랫폼 (대소문자 무시, 모르는 값은 빈 값) */
    public static Optional<ClientPlatform> fromValue(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String upperValue = value.strip().toUpperCase(Locale.ROOT);
        return Arrays.stream(values()).filter(platform -> platform.name().equals(upperValue)).findFirst();
    }
}
