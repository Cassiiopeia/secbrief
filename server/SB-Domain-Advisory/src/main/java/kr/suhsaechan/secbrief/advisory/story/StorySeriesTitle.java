package kr.suhsaechan.secbrief.advisory.story;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 연재 제목 판정 (순수 함수): 제목 앞 [시리즈 표시 + 회차] 접두어 > 시리즈 키 + 본문 제목
 * 같은 시리즈의 다른 회차는 틀이 같아 제목 유사도가 높아도 다른 글 (예: [2026 보안 이슈 결산-10])
 */
public final class StorySeriesTitle {

    // 제목 맨 앞 대괄호 한 덩어리
    private static final Pattern LEADING_BRACKET = Pattern.compile("^\\s*\\[([^\\]]{2,60})\\]\\s*(.*)$");
    private static final Pattern DIGIT = Pattern.compile("\\d");
    // 키에서 뺄 글자: 숫자·공백·기호 (글자만 남겨 "결산-10" 과 "결산-11" 이 같은 키가 되게)
    private static final Pattern NON_LETTER = Pattern.compile("[^\\p{L}]");
    private static final int MINIMUM_SERIES_KEY_LENGTH = 2;
    // 회차 숫자가 없어도 연재로 보는 낱말
    private static final List<String> SERIES_KEYWORDS = List.of("결산", "어워드", "연재", "시리즈", "기획", "특집", "칼럼");
    // 숫자가 있어도 연재가 아닌 접두어 (취약점 번호 표기)
    private static final String CVE_PREFIX = "CVE";

    private StorySeriesTitle() {
    }

    /** 연재 접두어의 시리즈 키 (연재가 아니면 빈 글자) */
    public static String toSeriesKey(String title) {
        Matcher matcher = matchLeadingBracket(title);
        if (matcher == null) {
            return "";
        }
        String bracketText = matcher.group(1);
        boolean isSeriesMark = DIGIT.matcher(bracketText).find()
                || SERIES_KEYWORDS.stream().anyMatch(bracketText::contains);
        String seriesKey = NON_LETTER.matcher(bracketText).replaceAll("");
        if (!isSeriesMark || seriesKey.length() < MINIMUM_SERIES_KEY_LENGTH || seriesKey.equalsIgnoreCase(CVE_PREFIX)) {
            return "";
        }
        return seriesKey.toLowerCase();
    }

    /** 접두어를 뺀 본문 제목 (접두어가 없으면 제목 그대로) */
    public static String toBodyTitle(String title) {
        Matcher matcher = matchLeadingBracket(title);
        return (matcher == null ? title : matcher.group(2)).strip();
    }

    /** 같은 시리즈의 서로 다른 글인지: 시리즈 키가 같고 본문 제목이 다름 */
    public static boolean isDifferentArticleOfSameSeries(String firstTitle, String secondTitle) {
        String seriesKey = toSeriesKey(firstTitle);
        return !seriesKey.isEmpty()
                && seriesKey.equals(toSeriesKey(secondTitle))
                && !toBodyTitle(firstTitle).equalsIgnoreCase(toBodyTitle(secondTitle));
    }

    private static Matcher matchLeadingBracket(String title) {
        if (title == null) {
            return null;
        }
        Matcher matcher = LEADING_BRACKET.matcher(title);
        return matcher.matches() ? matcher : null;
    }
}
