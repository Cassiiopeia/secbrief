package kr.suhsaechan.secbrief.application.admin.usage;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 일별 집계 묶음 (api_usage_daily.usage_group 값 = 이름, 32자 안): 표시 이름, 집계 종류 (ApiUsageKind)
 * 개인 식별값 없이 건수만: 공개 API 화면 요청은 요청 경로로, 그 밖의 종류는 기록하는 곳이 직접 더함
 */
@Getter
@RequiredArgsConstructor
public enum ApiUsageGroup {
    TODAY("오늘", ApiUsageKind.SCREEN_VIEW),
    ARTICLE_LIST("소식 목록", ApiUsageKind.SCREEN_VIEW),
    ARTICLE_DETAIL("소식 상세", ApiUsageKind.SCREEN_VIEW),
    // 화면 안 이미지 내려받기: 화면 요청 수에는 넣지 않음 (목록 1번에 여러 번 불림)
    ARTICLE_IMAGE("소식 이미지", ApiUsageKind.IMAGE),
    SEARCH("검색", ApiUsageKind.SCREEN_VIEW),
    KEYWORD("키워드", ApiUsageKind.SCREEN_VIEW),
    TREND("주간 추이", ApiUsageKind.SCREEN_VIEW),
    SOURCE("출처 상태", ApiUsageKind.SCREEN_VIEW),
    PUSH_DEVICE("알림 기기 등록", ApiUsageKind.SCREEN_VIEW),
    NOTIFICATION("알림함", ApiUsageKind.SCREEN_VIEW),
    // 보안 논문 목록·상세·트렌드·분야 (#193)
    PAPER("보안 논문", ApiUsageKind.SCREEN_VIEW),
    // 공유 링크 /a/{id} (ShareLinkVisitCountInterceptor): 사람 방문(일반 + 인앱 브라우저), 링크 미리보기 봇, 없는 기사
    SHARE_PAGE_VIEW("공유 페이지 방문", ApiUsageKind.SHARE_LINK),
    SHARE_PAGE_IN_APP_BROWSER("그중 인앱 브라우저", ApiUsageKind.SHARE_LINK),
    SHARE_PREVIEW_BOT("링크 미리보기 봇", ApiUsageKind.SHARE_LINK),
    SHARE_PAGE_NOT_FOUND("없는 기사 링크", ApiUsageKind.SHARE_LINK),
    // 공유 페이지 버튼 누름 (POST /api/v1/share-events)
    SHARE_OPEN_APP_CLICK("앱에서 열기 누름", ApiUsageKind.SHARE_LINK),
    SHARE_STORE_CLICK("스토어 버튼 누름", ApiUsageKind.SHARE_LINK),
    // 앱이 알림을 눌러 연 횟수 (POST /api/v1/notifications/{id}/opens)
    NOTIFICATION_OPEN("알림 누름", ApiUsageKind.NOTIFICATION_OPEN),
    // 푸시 발송 결과 (PushDeliveryRecorder·PushReceiptCheckService): 기기 1대 = 1건
    PUSH_ACCEPTED("푸시 접수", ApiUsageKind.PUSH_DELIVERY),
    PUSH_FAILED("푸시 발송 실패", ApiUsageKind.PUSH_DELIVERY),
    PUSH_DEVICE_UNREGISTERED("무효 기기 (지움)", ApiUsageKind.PUSH_DELIVERY),
    PUSH_HELD("방해 금지로 보류", ApiUsageKind.PUSH_DELIVERY),
    PUSH_RECEIPT_FAILED("접수증 전달 실패", ApiUsageKind.PUSH_DELIVERY),
    // 리텐션 (#127): 앱이 보낸 사용 이벤트 (POST /api/v1/usage-events), 좋아요 속도 제한 거부
    ARTICLE_SAVE("저장", ApiUsageKind.RETENTION),
    ARTICLE_UNSAVE("저장 풀기", ApiUsageKind.RETENTION),
    SUBSCRIBE_PILL_SHOWN("알림 받기 알약 보임", ApiUsageKind.RETENTION),
    SUBSCRIBE_PILL_TAPPED("알림 받기 알약 누름", ApiUsageKind.RETENTION),
    LOGIN_PROMPT_SHOWN("로그인 안내 보임", ApiUsageKind.RETENTION),
    LOGIN_PROMPT_SHOWN_FROM_SAVE("로그인 안내 보임 (저장)", ApiUsageKind.RETENTION),
    LOGIN_PROMPT_SHOWN_FROM_LIKE("로그인 안내 보임 (좋아요)", ApiUsageKind.RETENTION),
    LOGIN_PROMPT_SHOWN_FROM_FOLLOW("로그인 안내 보임 (관심 있어요)", ApiUsageKind.RETENTION),
    // 이름은 api_usage_daily.usage_group varchar(32) 안에 들어가야 함 (#243)
    LOGIN_PROMPT_SHOWN_FROM_CVE("로그인 안내 보임 (CVE 대응 기록)", ApiUsageKind.RETENTION),
    LOGIN_PROMPT_DISMISSED("로그인 안내 닫음", ApiUsageKind.RETENTION),
    REACTION_RATE_LIMITED("좋아요 속도 제한", ApiUsageKind.RETENTION),
    // 계정 (#127): 서버가 셈 (가입·로그인·삭제·인증 실패), Apple 토큰 철회 실패는 앱이 보냄
    ACCOUNT_SIGN_UP("가입", ApiUsageKind.ACCOUNT),
    ACCOUNT_SIGN_IN("로그인", ApiUsageKind.ACCOUNT),
    ACCOUNT_DELETE("계정 삭제", ApiUsageKind.ACCOUNT),
    ACCOUNT_AUTH_FAILED("인증 실패", ApiUsageKind.ACCOUNT),
    ACCOUNT_APPLE_REVOKE_FAILED("Apple 연결 끊기 실패", ApiUsageKind.ACCOUNT),
    ACCOUNT_KAKAO_TOKEN_ISSUED("카카오 토큰 발급", ApiUsageKind.ACCOUNT),
    ACCOUNT_KAKAO_TOKEN_REJECTED("카카오 토큰 거부", ApiUsageKind.ACCOUNT),
    ACCOUNT_PROVIDER_CLEANUP_FAILED("삭제 후처리 실패", ApiUsageKind.ACCOUNT),
    PUSH_UNLINK_KEY_MISMATCH("기기 해제 키 불일치", ApiUsageKind.ACCOUNT);

    // 집계 대상 경로 앞부분 (그 밖의 경로는 세지 않음: 상태 확인 등)
    private static final String API_PATH_PREFIX = "/api/v1/";
    private static final String PATH_DELIMITER = "/";
    private static final String ARTICLE_SEGMENT = "articles";
    private static final String ARTICLE_SEARCH_SEGMENT = "search";
    private static final String ARTICLE_IMAGE_SEGMENT = "image";
    // 저장한 소식 묶음 조회 (#127): 상세 화면 요청이 아니라 세지 않음
    private static final String ARTICLE_BY_IDS_SEGMENT = "by-ids";
    // 알림 점 확인 (앱을 열 때마다 불림): 화면 요청이 아니라 세지 않음
    private static final String NOTIFICATION_LATEST_SEGMENT = "latest";

    // 알림 누름 기록 (POST /api/v1/notifications/{id}/opens): 화면 요청이 아니라 경로로 세지 않음
    private static final String NOTIFICATION_OPEN_SEGMENT = "opens";

    private final String label;
    private final ApiUsageKind usageKind;

    /**
     * 화면 요청 묶음 목록 (이용 추이 그래프의 줄 순서)
     */
    public static List<ApiUsageGroup> screenViewGroups() {
        return groupsOf(ApiUsageKind.SCREEN_VIEW);
    }

    /**
     * 종류 1개의 묶음 목록 (선언 순서 = 화면 표 순서)
     */
    public static List<ApiUsageGroup> groupsOf(ApiUsageKind usageKind) {
        return Arrays.stream(values()).filter(group -> group.usageKind == usageKind).toList();
    }

    /**
     * 요청 경로 > 묶음 (예: /api/v1/articles/12/image > ARTICLE_IMAGE, 집계 대상이 아니면 빈 값)
     */
    public static Optional<ApiUsageGroup> fromRequestPath(String requestPath) {
        if (requestPath == null || !requestPath.startsWith(API_PATH_PREFIX)) {
            return Optional.empty();
        }
        String[] segments = requestPath.substring(API_PATH_PREFIX.length()).split(PATH_DELIMITER);
        if (segments.length == 0 || segments[0].isEmpty()) {
            return Optional.empty();
        }
        return switch (segments[0]) {
            case "today" -> onlyWhenSingleSegment(segments, TODAY);
            case ARTICLE_SEGMENT -> fromArticleSegments(segments);
            case "keywords" -> Optional.of(KEYWORD);
            case "trends" -> Optional.of(TREND);
            case "sources" -> onlyWhenSingleSegment(segments, SOURCE);
            case "push-devices" -> onlyWhenSingleSegment(segments, PUSH_DEVICE);
            case "notifications" -> isNotificationScreenRequest(segments) ? Optional.of(NOTIFICATION) : Optional.empty();
            case "papers" -> Optional.of(PAPER);
            default -> Optional.empty();
        };
    }

    // articles > 목록, articles/search > 검색, articles/{번호} > 상세, articles/{번호}/image > 이미지 (by-ids·좋아요는 세지 않음)
    private static Optional<ApiUsageGroup> fromArticleSegments(String[] segments) {
        if (segments.length == 1) {
            return Optional.of(ARTICLE_LIST);
        }
        if (segments.length == 2) {
            if (ARTICLE_BY_IDS_SEGMENT.equals(segments[1])) {
                return Optional.empty();
            }
            return Optional.of(ARTICLE_SEARCH_SEGMENT.equals(segments[1]) ? SEARCH : ARTICLE_DETAIL);
        }
        return segments.length == 3 && ARTICLE_IMAGE_SEGMENT.equals(segments[2])
                ? Optional.of(ARTICLE_IMAGE) : Optional.empty();
    }

    // 알림 점 확인(notifications/latest)·알림 누름 기록(notifications/{번호}/opens)은 화면 요청이 아님
    private static boolean isNotificationScreenRequest(String[] segments) {
        boolean isLatestCheck = segments.length == 2 && NOTIFICATION_LATEST_SEGMENT.equals(segments[1]);
        boolean isOpenRecord = segments.length == 3 && NOTIFICATION_OPEN_SEGMENT.equals(segments[2]);
        return !isLatestCheck && !isOpenRecord;
    }

    private static Optional<ApiUsageGroup> onlyWhenSingleSegment(String[] segments, ApiUsageGroup group) {
        return segments.length == 1 ? Optional.of(group) : Optional.empty();
    }
}
