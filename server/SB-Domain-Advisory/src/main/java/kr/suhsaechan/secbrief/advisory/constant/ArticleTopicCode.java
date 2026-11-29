package kr.suhsaechan.secbrief.advisory.constant;

import java.util.regex.Pattern;

/**
 * 주제 code 중 서버 코드가 동작을 거는 5개 (주제 목록 자체는 catalog_topic, #144)
 * GENERAL 기본값(분류 전·실패·맞는 주제 없음), EVENT 행사 요약 형식, POLICY·PRIVACY 대응 모아보기 제품 연결 제외, VULNERABILITY 관련 기사 주제 채우기 제외
 */
public final class ArticleTopicCode {

    public static final String GENERAL = "GENERAL";
    public static final String VULNERABILITY = "VULNERABILITY";
    // 컨퍼런스·세미나·교육·발표 모집(CFP) 같은 행사 소식
    public static final String EVENT = "EVENT";
    public static final String POLICY = "POLICY";
    public static final String PRIVACY = "PRIVACY";

    // code 모양: 영어 대문자·숫자·_ (1~32자, 처음은 대문자), article.topic 열 길이 32
    public static final String CODE_PATTERN = "^[A-Z][A-Z0-9_]{0,31}$";
    private static final Pattern COMPILED_CODE_PATTERN = Pattern.compile(CODE_PATTERN);

    private ArticleTopicCode() {
    }

    public static boolean isValidCode(String code) {
        return code != null && COMPILED_CODE_PATTERN.matcher(code).matches();
    }
}
