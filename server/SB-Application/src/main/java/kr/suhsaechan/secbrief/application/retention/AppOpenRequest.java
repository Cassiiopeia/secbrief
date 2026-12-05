package kr.suhsaechan.secbrief.application.retention;

/**
 * 앱 열림 보고 (서울 날짜마다 1번): 기기 첫 실행 날짜(YYYY-MM-DD), 플랫폼 (설치 id·토큰 없음)
 * 형식이 틀려도 거부하지 않고 세지 않음 (AppOpenReportPolicy)
 */
public record AppOpenRequest(String firstOpenedOn, String platform) {
}
