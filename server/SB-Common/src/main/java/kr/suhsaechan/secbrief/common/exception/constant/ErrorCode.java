package kr.suhsaechan.secbrief.common.exception.constant;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * API 에러 코드 단일 원본: 이름이 그대로 응답 errorCode (앱이 파싱)
 */
@Getter
@AllArgsConstructor
public enum ErrorCode {

    // 전역
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버에 문제가 생겼어요."),
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청을 다시 확인해 주세요."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "접근할 수 없어요."),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 내용을 찾을 수 없어요."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청 방식이에요."),

    // 요청 형식 (프레임워크 예외 변환용)
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "입력값을 다시 확인해 주세요."),
    MESSAGE_NOT_READABLE(HttpStatus.BAD_REQUEST, "요청 본문을 읽을 수 없어요."),
    MISSING_PARAMETER(HttpStatus.BAD_REQUEST, "필수 값이 빠졌어요."),
    TYPE_MISMATCH(HttpStatus.BAD_REQUEST, "값의 형식이 맞지 않아요."),
    INVALID_CURSOR(HttpStatus.BAD_REQUEST, "목록 위치 값이 올바르지 않아요."),

    // 관리자 페이지 (계정, 출처 관리)
    ADMIN_CURRENT_PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "현재 비밀번호가 맞지 않아요."),
    ADMIN_PASSWORD_POLICY_VIOLATION(HttpStatus.BAD_REQUEST, "새 비밀번호는 10자 이상으로, 영문과 숫자를 함께 써 주세요."),
    ADMIN_PASSWORD_CONFIRM_MISMATCH(HttpStatus.BAD_REQUEST, "새 비밀번호와 확인 값이 서로 달라요."),
    ADMIN_PASSWORD_UNCHANGED(HttpStatus.BAD_REQUEST, "지금 쓰는 비밀번호와 다른 값으로 정해 주세요."),
    SOURCE_INTERVAL_OUT_OF_RANGE(HttpStatus.BAD_REQUEST, "수집 주기는 5분에서 1440분 사이로 정해 주세요."),

    // 알림 기기 (방해 금지 시간)
    QUIET_HOURS_SAME_TIME(HttpStatus.BAD_REQUEST, "방해 금지 시간의 시작과 끝을 다르게 정해 주세요."),
    INVALID_TIME_ZONE(HttpStatus.BAD_REQUEST, "기기 시간대를 확인해 주세요."),

    // 관리자 공지사항
    NOTICE_TITLE_LENGTH(HttpStatus.BAD_REQUEST, "제목은 1자에서 100자 사이로 써 주세요."),
    NOTICE_BODY_LENGTH(HttpStatus.BAD_REQUEST, "본문은 1자에서 5000자 사이로 써 주세요."),
    NOTICE_LINK_URL_INVALID(HttpStatus.BAD_REQUEST, "링크는 http 또는 https 로 시작하는 주소로 넣어 주세요."),
    // 공지 모달·버튼·이미지 (#130)
    NOTICE_DATE_TIME_INVALID(HttpStatus.BAD_REQUEST, "노출 시각을 날짜와 시각으로 넣어 주세요."),
    NOTICE_DISPLAY_WINDOW_INVALID(HttpStatus.BAD_REQUEST, "노출 끝 시각은 시작 시각보다 뒤로 정해 주세요."),
    NOTICE_PRIORITY_RANGE(HttpStatus.BAD_REQUEST, "우선순위는 0에서 100 사이 숫자로 정해 주세요."),
    NOTICE_TARGET_PLATFORM_INVALID(HttpStatus.BAD_REQUEST, "대상은 전체, iOS, Android 중에서 골라 주세요."),
    NOTICE_CTA_KIND_INVALID(HttpStatus.BAD_REQUEST, "버튼 종류는 없음, 앱 화면, 웹 주소 중에서 골라 주세요."),
    NOTICE_CTA_LABEL_LENGTH(HttpStatus.BAD_REQUEST, "버튼 글자는 20자 안으로 써 주세요."),
    NOTICE_CTA_APP_ROUTE_INVALID(HttpStatus.BAD_REQUEST, "앱 화면은 목록에 있는 경로로 넣어 주세요."),
    NOTICE_IMAGE_ALT_TEXT_LENGTH(HttpStatus.BAD_REQUEST, "이미지 설명은 200자 안으로 써 주세요."),
    NOTICE_IMAGE_TOO_LARGE(HttpStatus.BAD_REQUEST, "이미지는 5MB 이하로 올려 주세요."),
    NOTICE_IMAGE_INVALID(HttpStatus.BAD_REQUEST, "JPEG, PNG, WebP, GIF 이미지로 올려 주세요. 긴 변이 300px 이상이어야 해요."),
    NOTICE_PUSH_SCHEDULED(HttpStatus.BAD_REQUEST, "예약 공지는 푸시를 함께 보낼 수 없어요. 노출 시작을 비우거나 푸시를 꺼 주세요."),
    NOTICE_IMAGE_STORAGE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "이미지 저장소가 설정되지 않아 이미지를 올릴 수 없어요."),

    // 외부 연동 (보안 공지 출처, AI 제공자)
    EXTERNAL_API_ERROR(HttpStatus.BAD_GATEWAY, "외부 서비스 응답에 문제가 있어요."),
    FEED_PARSE_ERROR(HttpStatus.BAD_GATEWAY, "외부 소식 형식을 읽지 못했어요."),
    AI_API_ERROR(HttpStatus.BAD_GATEWAY, "AI 처리에 문제가 있어요."),

    // 자체 저장소 (기사 대표 이미지)
    IMAGE_STORAGE_ERROR(HttpStatus.BAD_GATEWAY, "이미지를 불러오지 못했어요."),

    // 앱 의견 보내기·버그 제보 (#149)
    FEEDBACK_MESSAGE_LENGTH(HttpStatus.BAD_REQUEST, "내용은 1자에서 2000자 사이로 써 주세요."),
    FEEDBACK_REPLY_EMAIL_INVALID(HttpStatus.BAD_REQUEST, "회신받을 이메일 주소를 다시 확인해 주세요."),
    FEEDBACK_INSTALLATION_ID_INVALID(HttpStatus.BAD_REQUEST, "앱 정보를 읽지 못했어요. 앱을 다시 열어 주세요."),
    FEEDBACK_CATEGORY_NOT_FOUND(HttpStatus.BAD_REQUEST, "없는 제보 종류예요. 화면을 새로 고친 뒤 다시 골라 주세요."),
    FEEDBACK_IMAGE_COUNT_EXCEEDED(HttpStatus.BAD_REQUEST, "사진은 3장까지 보낼 수 있어요."),
    FEEDBACK_IMAGE_TOO_LARGE(HttpStatus.BAD_REQUEST, "사진은 1장에 5MB 이하로 보내 주세요."),
    FEEDBACK_IMAGE_INVALID(HttpStatus.BAD_REQUEST, "JPEG, PNG, WebP 사진으로 보내 주세요."),
    FEEDBACK_DIAGNOSTICS_INVALID(HttpStatus.BAD_REQUEST, "진단 정보 형식을 다시 확인해 주세요."),
    FEEDBACK_DIAGNOSTICS_TOO_LARGE(HttpStatus.BAD_REQUEST, "진단 정보가 너무 커요. 진단 정보 없이 보내 주세요."),
    FEEDBACK_UPLOAD_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "보내는 내용이 너무 커요. 사진 수를 줄여 주세요."),
    FEEDBACK_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "제보를 많이 보냈어요. 잠시 후 다시 보내 주세요."),
    FEEDBACK_REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 제보예요. 보관 기간이 지났을 수 있어요."),
    FEEDBACK_MEMO_LENGTH(HttpStatus.BAD_REQUEST, "메모는 2000자 안으로 써 주세요."),
    FEEDBACK_CATEGORY_CODE_INVALID(HttpStatus.BAD_REQUEST, "종류 코드는 영어 소문자·숫자·- 로 32자 안에서 정해 주세요."),
    FEEDBACK_CATEGORY_CODE_DUPLICATED(HttpStatus.BAD_REQUEST, "같은 코드의 종류가 이미 있어요."),
    FEEDBACK_CATEGORY_NAME_INVALID(HttpStatus.BAD_REQUEST, "이름은 1자에서 40자, 설명은 200자 안으로 써 주세요."),

    // 관리자 설정 저장소 (system_config)
    CONFIG_KEY_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 설정이에요."),
    CONFIG_VALUE_REQUIRED(HttpStatus.BAD_REQUEST, "값을 입력해 주세요."),
    CONFIG_VALUE_NOT_NUMBER(HttpStatus.BAD_REQUEST, "숫자로 입력해 주세요."),
    CONFIG_VALUE_OUT_OF_RANGE(HttpStatus.BAD_REQUEST, "허용 범위 안의 값을 입력해 주세요."),
    CONFIG_VALUE_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "고를 수 있는 값이 아니에요."),
    CONFIG_VALUE_TOO_LONG(HttpStatus.BAD_REQUEST, "값이 너무 길어요."),
    CONFIG_NOT_EDITABLE_HERE(HttpStatus.BAD_REQUEST, "이 설정은 전용 화면에서 바꿔 주세요."),
    SECRET_MASTER_KEY_MISSING(HttpStatus.SERVICE_UNAVAILABLE, "암호화 마스터 키가 없어 비밀값을 저장할 수 없어요."),

    // 관리자 AI 키 · 제공자
    AI_KEY_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 키예요. 화면을 새로 고쳐 주세요."),
    AI_KEY_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST, "등록할 수 있는 키 개수를 넘었어요."),
    AI_KEY_INVALID_NICKNAME(HttpStatus.BAD_REQUEST, "별명 길이를 다시 확인해 주세요."),
    AI_KEY_DUPLICATED_NICKNAME(HttpStatus.BAD_REQUEST, "같은 별명의 키가 이미 있어요."),
    AI_KEY_INVALID_VALUE(HttpStatus.BAD_REQUEST, "키 값을 공백 없이 통째로 붙여 넣어 주세요."),
    AI_KEY_DUPLICATED(HttpStatus.BAD_REQUEST, "이미 등록한 키예요."),
    AI_KEY_LIST_UNREADABLE(HttpStatus.SERVICE_UNAVAILABLE, "저장한 키 목록을 읽지 못해 바꿀 수 없어요. 저장할 때 쓴 마스터 키로 서버를 다시 띄워 주세요."),
    AI_PROVIDER_UNKNOWN(HttpStatus.BAD_REQUEST, "모르는 AI 제공자예요."),

    // 분류 태그 (관리자 화면, #93)
    CATALOG_TAG_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 분류 항목이에요. 화면을 새로 고쳐 주세요."),
    CATALOG_TAG_CODE_INVALID(HttpStatus.BAD_REQUEST, "코드는 영어 소문자·숫자·- 로 64자 안에서 정해 주세요."),
    CATALOG_TAG_CODE_DUPLICATED(HttpStatus.BAD_REQUEST, "같은 종류에 같은 코드가 이미 있어요."),
    CATALOG_TAG_NAME_INVALID(HttpStatus.BAD_REQUEST, "이름은 1자에서 80자, 짧은 이름은 1자에서 40자 사이로 써 주세요."),
    CATALOG_TAG_REFERENCE_INVALID(HttpStatus.BAD_REQUEST, "묶음·분야는 있는 코드로 골라 주세요."),
    CATALOG_TOPIC_CODE_INVALID(HttpStatus.BAD_REQUEST, "주제 코드는 영어 대문자·숫자·_ 로 32자 안에서 정해 주세요."),
    CATALOG_TOPIC_DESCRIPTION_TOO_LONG(HttpStatus.BAD_REQUEST, "AI 설명은 300자 안으로 써 주세요."),
    CATALOG_TOPIC_GENERAL_REQUIRED(HttpStatus.BAD_REQUEST, "일반 주제는 숨길 수 없어요. 맞는 주제가 없을 때 쓰는 기본값이에요."),
    CATALOG_PROPOSAL_TARGET_INVALID(HttpStatus.BAD_REQUEST, "합칠 항목을 같은 종류의 목록에서 골라 주세요."),

    // 이상 감지 · 운영자 알림 (#167)
    HEALTH_MONITOR_UNKNOWN(HttpStatus.BAD_REQUEST, "모르는 감시 항목이에요. 화면을 새로 고쳐 주세요."),
    HEALTH_RULE_THRESHOLD_INVALID(HttpStatus.BAD_REQUEST, "기준값을 안내한 범위 안의 숫자로 정해 주세요."),
    OPERATOR_ALERT_SUBSCRIPTION_INVALID(HttpStatus.BAD_REQUEST, "이 브라우저의 알림 등록 값을 읽지 못했어요. 다시 등록해 주세요."),
    OPERATOR_ALERT_ENDPOINT_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "지원하는 브라우저 알림 서비스가 아니에요. Chrome·Edge·Firefox·Safari 로 등록해 주세요."),
    OPERATOR_ALERT_SUBSCRIPTION_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 알림 기기예요. 화면을 새로 고쳐 주세요."),
    OPERATOR_ALERT_KEY_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "운영자 알림 서버 키를 만들거나 읽지 못했어요. 암호화 마스터 키 설정을 확인해 주세요."),
    OPERATOR_ALERT_NO_RECIPIENT(HttpStatus.BAD_REQUEST, "알림 받을 기기를 먼저 등록해 주세요."),

    // 같은 사건 묶음 (#163, 관리자 화면)
    STORY_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 묶음이에요. 화면을 새로 고쳐 주세요."),
    STORY_MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "이 묶음에 없는 기사예요. 화면을 새로 고쳐 주세요."),
    STORY_MERGE_TARGET_INVALID(HttpStatus.BAD_REQUEST, "합칠 묶음은 다른 묶음 번호로 골라 주세요."),
    // 공통 검토 큐 (#168, 모든 종류 공통)
    REVIEW_ITEM_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 후보예요. 화면을 새로 고쳐 주세요."),
    REVIEW_ITEM_ALREADY_RESOLVED(HttpStatus.CONFLICT, "이미 처리한 후보예요. 화면을 새로 고쳐 주세요."),
    REVIEW_ACTION_NOT_FOUND(HttpStatus.BAD_REQUEST, "이 후보에 할 수 없는 처리예요. 화면을 새로 고쳐 주세요."),
    REVIEW_ACTION_INPUT_REQUIRED(HttpStatus.BAD_REQUEST, "처리에 필요한 값을 모두 넣어 주세요."),
    SEARCH_ALIAS_TARGET_INVALID(HttpStatus.BAD_REQUEST, "별칭을 더할 제품·기술 분야를 목록에서 골라 주세요."),
    ALERT_MISMATCH_TERM_NOT_FOUND(HttpStatus.BAD_REQUEST, "그 항목의 분류 낱말에 없는 별칭이에요. 분류 낱말에 있는 그대로 써 주세요."),
    ALERT_MISMATCH_ARTICLE_NOT_FOUND(HttpStatus.NOT_FOUND, "연결된 기사가 지워졌어요. 무시로 정리해 주세요."),

    // 알림 피드백 (#165)
    NOTIFICATION_FEEDBACK_REASON_NOT_FOUND(HttpStatus.BAD_REQUEST, "고를 수 없는 사유예요. 화면을 새로 고친 뒤 다시 골라 주세요."),

    // 관심 기술 1개 켜기 (지금 카탈로그에 없는 code, #128)
    INTEREST_TAG_NOT_FOUND(HttpStatus.NOT_FOUND, "찾는 관심 기술이 없어요. 목록을 새로 고친 뒤 다시 골라 주세요."),

    // 관리자 다시 요약 (#129)
    ARTICLE_RESUMMARY_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "요약이 있거나 이미 요약을 기다리는 기사예요."),
    ARTICLE_SOURCE_TEXT_REFETCH_NOT_SUPPORTED(HttpStatus.BAD_REQUEST, "이 출처는 요약할 글을 다시 받지 않아요. 원문 링크로 확인해 주세요."),
    ARTICLE_SOURCE_TEXT_NOT_RECOVERED(HttpStatus.BAD_GATEWAY, "원문에서 요약할 글을 받지 못했어요. 잠시 뒤 다시 해 주세요."),
    ARTICLE_BRIEF_NOT_FOUND(HttpStatus.BAD_REQUEST, "브리핑이 없는 기사예요. 화면을 새로 고쳐 주세요."),
    ARTICLE_BRIEF_CHANGED(HttpStatus.CONFLICT, "그 사이 브리핑이 바뀌었어요. 새 브리핑은 따로 점검해요. 이 항목은 '문제 없음'으로 닫아 주세요."),

    // 보안 논문 (#193)
    PAPER_TREND_NOT_FOUND(HttpStatus.NOT_FOUND, "그 주의 연구 트렌드가 없어요. 다른 주를 골라 주세요."),
    PAPER_ABSTRACT_NOT_AVAILABLE(HttpStatus.BAD_REQUEST, "요약할 초록이 남아 있지 않은 논문이에요. 제목·링크만으로 두거나 숨겨 주세요."),
    PAPER_TOPIC_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 연구 분야예요. 목록을 새로 고친 뒤 다시 골라 주세요."),
    PAPER_TOPIC_CODE_INVALID(HttpStatus.BAD_REQUEST, "분야 코드는 영어 대문자·숫자·_ 로 32자 이내로 써 주세요."),
    PAPER_TOPIC_DUPLICATED(HttpStatus.CONFLICT, "이미 있는 분야 코드예요. 다른 코드를 써 주세요."),
    PAPER_TOPIC_OTHER_LOCKED(HttpStatus.BAD_REQUEST, "기타 분야는 숨길 수 없어요."),
    PAPER_TOPIC_NAME_INVALID(HttpStatus.BAD_REQUEST, "분야 이름은 1~50자로 써 주세요."),
    PAPER_TOPIC_DESCRIPTION_TOO_LONG(HttpStatus.BAD_REQUEST, "AI 설명은 300자 이내로 써 주세요."),
    PAPER_TREND_SUMMARY_TOO_LONG(HttpStatus.BAD_REQUEST, "트렌드 단락은 1000자 이내로 써 주세요."),

    // 로그인 · 계정 · 저장 · 좋아요 (#127, 문구는 설계 §6.3)
    AUTH_TOKEN_MISSING(HttpStatus.UNAUTHORIZED, "로그인이 필요해요. 다시 로그인해 주세요."),
    AUTH_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "로그인 정보를 확인하지 못했어요. 다시 로그인해 주세요."),
    AUTH_PROVIDER_NOT_SUPPORTED(HttpStatus.BAD_REQUEST, "지원하지 않는 로그인 방식이에요."),
    ACCOUNT_NOT_FOUND(HttpStatus.NOT_FOUND, "계정을 찾지 못했어요. 다시 로그인해 주세요."),
    AUTH_PROVIDER_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "로그인하지 못했어요. 다시 시도해 주세요."),
    AUTH_PROVIDER_DISABLED(HttpStatus.SERVICE_UNAVAILABLE, "지금은 이 방법으로 로그인할 수 없어요. 다른 방법을 써 주세요."),
    AUTH_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "잠시 뒤 다시 시도해 주세요."),
    PROVIDER_CLEANUP_FAILURE_NOT_FOUND(HttpStatus.NOT_FOUND, "다시 시도할 항목이 없어요. 화면을 새로 고쳐 주세요."),
    PUSH_DEVICE_LINKED_TO_OTHER_ACCOUNT(HttpStatus.CONFLICT, "이 기기는 다른 계정에 연결돼 있어요. 그 계정에서 로그아웃하면 쓸 수 있어요."),
    SAVED_ARTICLE_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "저장은 300개까지 할 수 있어요. 오래된 소식을 풀어 주세요."),
    FOLLOW_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "관심 사안은 100개까지 둘 수 있어요."),
    INVALID_CVE_ID(HttpStatus.BAD_REQUEST, "CVE 번호 형식이 맞지 않아요."),
    CVE_RESPONSE_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "대응 기록은 1000개까지 남길 수 있어요."),
    CVE_SUBSCRIPTION_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "구독한 CVE는 100개까지 둘 수 있어요."),
    CVE_NOT_FOUND(HttpStatus.NOT_FOUND, "아직 시큐브리프에 없는 CVE예요."),
    REACTION_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "잠시 뒤 다시 눌러 주세요."),
    ARTICLE_NOT_FOUND(HttpStatus.NOT_FOUND, "찾는 소식이 없어요. 목록을 새로 고쳐 주세요."),
    INSTALLATION_ID_INVALID(HttpStatus.BAD_REQUEST, "앱 정보를 읽지 못했어요. 앱을 다시 열어 주세요.");

    private final HttpStatus status;
    private final String message;
}
