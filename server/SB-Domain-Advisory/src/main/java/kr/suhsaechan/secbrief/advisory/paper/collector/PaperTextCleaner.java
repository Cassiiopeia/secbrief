package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;

/**
 * 논문 수집 글 정리 공통: 공백 정리, 태그 제거, 저자 이름 나누기, http(s) 주소·DOI 확인
 * 값이 비면 null (수집기가 "없음"으로 다룸)
 */
final class PaperTextCleaner {

    private static final Pattern WHITESPACE_RUN = Pattern.compile("\\s+");
    // 평문 초록(arXiv, ePrint)에 섞이는 흔한 HTML 태그만 (수식의 a<b 같은 글자는 그대로 둠)
    private static final Pattern KNOWN_MARKUP_TAG = Pattern.compile(
            "</?(?:p|br|i|b|em|strong|sub|sup|span|div|a|ul|ol|li|code|tt|u)(?:\\s[^<>]*)?/?>",
            Pattern.CASE_INSENSITIVE);
    // 저자 구분: 쉼표, 세미콜론, 낱말 and
    private static final Pattern AUTHOR_SEPARATOR = Pattern.compile("\\s*(?:[,;]|\\band\\b)\\s*");
    private static final String DOI_PREFIX = "10.";

    private PaperTextCleaner() {
    }

    /** 앞뒤 공백 제거 + 연속 공백 1칸 (비면 null) */
    static String toCleanTextOrNull(String text) {
        if (text == null) {
            return null;
        }
        String cleanText = WHITESPACE_RUN.matcher(text).replaceAll(" ").strip();
        return cleanText.isEmpty() ? null : cleanText;
    }

    /** HTML·JATS 조각 > 평문 (엔티티 해석 포함) */
    static String toPlainTextFromHtmlOrNull(String html) {
        return html == null ? null : toCleanTextOrNull(Jsoup.parse(html).text());
    }

    /** 평문에 섞인 흔한 HTML 태그만 지움 > 공백 정리 */
    static String stripKnownMarkupTagsOrNull(String text) {
        return text == null ? null : toCleanTextOrNull(KNOWN_MARKUP_TAG.matcher(text).replaceAll(" "));
    }

    /** "A, B and C; D" > [A, B, C, D] (빈 이름 버림) */
    static List<String> splitAuthorNames(String authorText) {
        if (authorText == null) {
            return List.of();
        }
        return Arrays.stream(AUTHOR_SEPARATOR.split(authorText))
                .map(PaperTextCleaner::toCleanTextOrNull)
                .filter(name -> name != null)
                .toList();
    }

    /** http·https 이고 호스트가 있는 주소만 (아니면 null) */
    static String toHttpUrlOrNull(String url) {
        String cleanUrl = toCleanTextOrNull(url);
        if (cleanUrl == null) {
            return null;
        }
        try {
            URI uri = new URI(cleanUrl);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            boolean isHttpScheme = scheme.equals("http") || scheme.equals("https");
            return isHttpScheme && uri.getHost() != null ? cleanUrl : null;
        } catch (URISyntaxException exception) {
            return null;
        }
    }

    /** "10." 으로 시작하는 값만 DOI (아니면 null) */
    static String toDoiOrNull(String doi) {
        String cleanDoi = toCleanTextOrNull(doi);
        return cleanDoi != null && cleanDoi.startsWith(DOI_PREFIX) ? cleanDoi : null;
    }
}
