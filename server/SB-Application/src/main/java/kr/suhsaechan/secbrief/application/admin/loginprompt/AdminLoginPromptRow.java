package kr.suhsaechan.secbrief.application.admin.loginprompt;

/**
 * 로그인 안내 표 1행: 안내가 뜬 동작, 보임(7일·30일), 닫음(7일·30일)
 * 닫음은 동작별로 세지 않아 null = 집계 없음, 로그인 이어짐은 안내 경로별로 세지 않아 표에 값 없음
 */
public record AdminLoginPromptRow(String label, long recent7DaysShownCount, long recent30DaysShownCount,
                                  Long recent7DaysDismissedCount, Long recent30DaysDismissedCount) {
}
