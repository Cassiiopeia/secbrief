package kr.suhsaechan.secbrief.application.notification.notice;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 공지 버튼의 앱 화면 경로 규칙: 화면 9개(고정 경로) + 상세 2종(기사·공지 번호) + 선택 쿼리
 * 화면 경로 = 앱 notice-call-to-action-target.ts NOTICE_SCREEN_ROUTES (앱 server-contract.test 가 비교)
 */
public final class NoticeAppRoutePolicy {

    // 경로 최대 길이 (notice_display.cta_app_route 열 길이)
    public static final int MAXIMUM_ROUTE_LENGTH = 200;

    /**
     * 관리자 화면 고르기 목록 (경로 > 이름)
     */
    public record NoticeAppRouteChoice(String route, String label) {
    }

    // 화면 9개: 앱 NOTICE_SCREEN_ROUTES 와 같음
    public static final List<NoticeAppRouteChoice> SCREEN_ROUTE_CHOICES = List.of(
            new NoticeAppRouteChoice("/", "홈"),
            new NoticeAppRouteChoice("/news", "소식"),
            new NoticeAppRouteChoice("/vulnerability", "취약점"),
            new NoticeAppRouteChoice("/explore", "탐색"),
            new NoticeAppRouteChoice("/search", "검색"),
            new NoticeAppRouteChoice("/notifications", "알림함"),
            new NoticeAppRouteChoice("/settings", "더보기"),
            new NoticeAppRouteChoice("/interests", "관심 기술"),
            new NoticeAppRouteChoice("/alert-level", "사이버위기 경보"));

    // 상세 2종: /articles/{번호}, /notices/{번호}
    private static final Pattern DETAIL_PATH = Pattern.compile("/(articles|notices)/\\d{1,18}");
    // 쿼리: 이름=값 (영문·숫자·_·-) 을 & 로 이음 (예: ?segment=NOTICE)
    private static final Pattern QUERY = Pattern.compile("[A-Za-z]{1,40}=[A-Za-z0-9_-]{1,80}(&[A-Za-z]{1,40}=[A-Za-z0-9_-]{1,80})*");
    private static final String QUERY_SEPARATOR = "?";

    private NoticeAppRoutePolicy() {
    }

    /**
     * 앱이 여는 경로인지: 길이 > 경로(화면 9개 또는 상세 2종) > 쿼리 모양
     */
    public static boolean isAllowedAppRoute(String route) {
        if (route == null || route.isEmpty() || route.length() > MAXIMUM_ROUTE_LENGTH) {
            return false;
        }
        int queryStart = route.indexOf(QUERY_SEPARATOR);
        String path = queryStart < 0 ? route : route.substring(0, queryStart);
        String query = queryStart < 0 ? null : route.substring(queryStart + 1);
        boolean isKnownPath = SCREEN_ROUTE_CHOICES.stream().anyMatch(choice -> choice.route().equals(path))
                || DETAIL_PATH.matcher(path).matches();
        return isKnownPath && (query == null || QUERY.matcher(query).matches());
    }
}
