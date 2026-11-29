package kr.suhsaechan.secbrief.member.constant;

import java.util.List;

/**
 * 공지 모달 대상 플랫폼 3개 (이름이 그대로 API 값·DB 값): ALL 전체, IOS, ANDROID
 * 웹 미리보기·모르는 플랫폼은 ALL 공지만 받음
 */
public enum NoticeTargetPlatform {
    ALL,
    IOS,
    ANDROID;

    /**
     * 앱이 보낸 플랫폼 글자 > 받을 수 있는 대상 목록 (IOS > [ALL, IOS], ANDROID > [ALL, ANDROID], 그 밖 > [ALL])
     */
    public static List<NoticeTargetPlatform> toReceivableTargets(String requestedPlatform) {
        if (IOS.name().equalsIgnoreCase(requestedPlatform)) {
            return List.of(ALL, IOS);
        }
        if (ANDROID.name().equalsIgnoreCase(requestedPlatform)) {
            return List.of(ALL, ANDROID);
        }
        return List.of(ALL);
    }
}
