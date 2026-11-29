package kr.suhsaechan.secbrief.common.logging;

import java.util.regex.Pattern;

/**
 * 요청 id 형식 단일 지점: 헤더 이름, 받는 모양(영숫자·- 8~64자), 검색어 정리 (요청 id 필터·제보 검색·로그 화면이 같이 씀)
 * 앱(mobile 진단 로그)이 만드는 id 도 이 모양 (#149)
 */
public final class RequestIdFormat {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    // 받는 요청 id 모양 (그 밖은 로그 줄 오염 방지로 버리고 새로 만듦)
    private static final Pattern ACCEPTED_REQUEST_ID = Pattern.compile("[A-Za-z0-9-]{8,64}");
    // 검색어에서 뺄 글자 (요청 id 에 없는 글자)
    private static final Pattern NON_REQUEST_ID_CHARACTER = Pattern.compile("[^A-Za-z0-9-]");

    private RequestIdFormat() {
    }

    /** 헤더 값이 받는 모양인지 */
    public static boolean isAcceptedRequestId(String requestId) {
        return requestId != null && ACCEPTED_REQUEST_ID.matcher(requestId).matches();
    }

    /** 검색어 > 요청 id 에 쓰는 글자만 남긴 글 */
    public static String toSearchableRequestIdText(String searchText) {
        return NON_REQUEST_ID_CHARACTER.matcher(searchText).replaceAll("");
    }
}
