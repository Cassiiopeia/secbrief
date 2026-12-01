package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Crossref works 주소 만들기: 출처 주소(날짜·쪽 없음) + 등록일 거름, 쪽 크기, 받을 열, 쪽 위치(offset)
 * 커서(cursor) 쪽 넘김은 쓰지 않음: 커서를 쓰면 학회 이름 검색의 관련도 순서가 사라져 엉뚱한 학회만 옴
 * 출처 주소의 다른 값(query, filter)은 인코딩된 그대로 둠
 */
final class CrossrefWorksUrl {

    // 한 쪽 항목 수 (Crossref 최대 1000, 학회 하나 하루치에 충분)
    static final int ROWS_PER_PAGE = 100;
    // DOI 1건 조회 주소 앞부분
    private static final String WORK_URL_PREFIX = "https://api.crossref.org/works/";
    private static final String FILTER_KEY = "filter";
    private static final String CONTAINER_TITLE_QUERY_KEY = "query.container-title";
    // 받을 열 (응답 크기 줄임)
    private static final String SELECTED_FIELDS = "DOI,title,author,container-title,published,created,abstract,license,URL,type";
    // 수집기가 붙이는 값: 출처 주소에 있으면 빼고 다시 붙임
    private static final Set<String> PAGING_KEYS = Set.of("rows", "cursor", "select", "offset");

    private CrossrefWorksUrl() {
    }

    /** fromCreatedDate: yyyy-MM-dd, offset: 건너뛸 항목 수 (첫 쪽 0) */
    static String toPageUrl(String feedUrl, String fromCreatedDate, int offset) {
        int queryStart = feedUrl.indexOf('?');
        String baseUrl = queryStart < 0 ? feedUrl : feedUrl.substring(0, queryStart);
        List<String> parameters = new ArrayList<>();
        boolean hasFilter = false;
        for (String parameter : toRawParameters(feedUrl)) {
            String key = toKey(parameter);
            if (PAGING_KEYS.contains(key)) {
                continue;
            }
            if (FILTER_KEY.equals(key)) {
                parameter = parameter + ",from-created-date:" + fromCreatedDate;
                hasFilter = true;
            }
            parameters.add(parameter);
        }
        if (!hasFilter) {
            parameters.add(FILTER_KEY + "=from-created-date:" + fromCreatedDate);
        }
        parameters.add("rows=" + ROWS_PER_PAGE);
        parameters.add("select=" + SELECTED_FIELDS);
        parameters.add("offset=" + offset);
        return baseUrl + "?" + String.join("&", parameters);
    }

    /** DOI 1건 주소 (DOI 의 / 는 경로 구분 그대로, 나머지는 인코딩) */
    static String toWorkUrl(String doi) {
        return WORK_URL_PREFIX + URLEncoder.encode(doi, StandardCharsets.UTF_8).replace("%2F", "/");
    }

    /** 출처 주소의 학회 이름 검색어 (디코딩, 없으면 null) */
    static String findContainerTitleQuery(String feedUrl) {
        return toRawParameters(feedUrl).stream()
                .filter(parameter -> CONTAINER_TITLE_QUERY_KEY.equals(toKey(parameter)))
                .map(parameter -> URLDecoder.decode(parameter.substring(parameter.indexOf('=') + 1), StandardCharsets.UTF_8))
                .findFirst()
                .orElse(null);
    }

    private static List<String> toRawParameters(String feedUrl) {
        int queryStart = feedUrl.indexOf('?');
        if (queryStart < 0 || queryStart == feedUrl.length() - 1) {
            return List.of();
        }
        return Arrays.stream(feedUrl.substring(queryStart + 1).split("&"))
                .filter(parameter -> !parameter.isBlank())
                .toList();
    }

    private static String toKey(String parameter) {
        int equalsIndex = parameter.indexOf('=');
        return equalsIndex < 0 ? parameter : parameter.substring(0, equalsIndex);
    }
}
