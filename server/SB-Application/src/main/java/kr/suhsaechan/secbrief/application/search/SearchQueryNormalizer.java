package kr.suhsaechan.secbrief.application.search;

import java.util.Locale;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogNameNormalizer;
import kr.suhsaechan.secbrief.common.text.TextTruncation;

/**
 * 검색어 정규화 (#166, 원문 그대로 저장 안 함): 집계 키(분류 별칭 비교와 같은 CatalogNameNormalizer 값), 보이는 표기, 개인 식별 값 거르기, 이어 찾기 판정
 * 거르는 값 3개: 메일 주소, 숫자 9자리 넘게 이어진 값(전화번호 등, CVE 번호 제외), IPv4 주소
 */
public final class SearchQueryNormalizer {

    // 보이는 표기 최대 길이 (search_query_daily.display_query)
    public static final int MAXIMUM_DISPLAY_QUERY_LENGTH = 100;
    // 집계 키 최소 길이 (한 글자 키는 잡음)
    static final int MINIMUM_QUERY_KEY_LENGTH = 2;
    private static final Pattern WHITESPACES = Pattern.compile("\\s+");
    private static final Pattern EMAIL_ADDRESS = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
    private static final Pattern IPV4_ADDRESS = Pattern.compile("(?<![\\d.])\\d{1,3}(?:\\.\\d{1,3}){3}(?![\\d.])");
    // 숫자 9자리 이상 (사이에 공백·-·. 하나씩 허용: 010-1234-5678, 주민번호 꼴)
    private static final Pattern LONG_DIGIT_RUN = Pattern.compile("\\d(?:[\\s.-]?\\d){8,}");
    private static final Pattern CVE_ID = Pattern.compile("cve-\\d{4}-\\d{4,}", Pattern.CASE_INSENSITIVE);

    private SearchQueryNormalizer() {
    }

    /** 검색어 > 집계 키 (공백·가운뎃점·-·_·. 제거 + 소문자), 너무 짧으면 빈 글자 */
    public static String toQueryKey(String searchText) {
        String queryKey = CatalogNameNormalizer.normalize(searchText);
        return queryKey.length() < MINIMUM_QUERY_KEY_LENGTH ? "" : queryKey;
    }

    /** 검색어 > 보이는 표기 (소문자 + 공백 하나, 100자) */
    public static String toDisplayQuery(String searchText) {
        String displayQuery = WHITESPACES.matcher(searchText.strip().toLowerCase(Locale.ROOT)).replaceAll(" ");
        return TextTruncation.truncateKeepingSurrogatePairs(displayQuery, MAXIMUM_DISPLAY_QUERY_LENGTH);
    }

    /** 개인 식별 가능성이 있는 검색어인지 (세지도 저장하지도 않음) */
    public static boolean hasPersonalInformation(String searchText) {
        if (EMAIL_ADDRESS.matcher(searchText).find() || IPV4_ADDRESS.matcher(searchText).find()) {
            return true;
        }
        return LONG_DIGIT_RUN.matcher(CVE_ID.matcher(searchText).replaceAll(" ")).find();
    }

    /** 앞 검색어 > 이번 검색어가 다른 낱말로 다시 찾은 것인지 (서로 앞부분이면 입력 중으로 봄: 아파 > 아파치) */
    public static boolean isRefinement(String previousQueryKey, String queryKey) {
        if (previousQueryKey.isEmpty() || queryKey.isEmpty() || previousQueryKey.equals(queryKey)) {
            return false;
        }
        return !previousQueryKey.startsWith(queryKey) && !queryKey.startsWith(previousQueryKey);
    }
}
