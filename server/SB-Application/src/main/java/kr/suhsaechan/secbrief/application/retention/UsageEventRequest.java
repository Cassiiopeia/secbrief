package kr.suhsaechan.secbrief.application.retention;

/**
 * 앱 사용 이벤트 1건: 종류 이름 (UsageEventService.APP_REPORTED_GROUPS, 모르는 값은 세지 않음)
 */
public record UsageEventRequest(String type) {
}
