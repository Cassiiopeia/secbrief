package kr.suhsaechan.secbrief.member.account;

/**
 * 계정 알림 기록 1건: 종류, 대상(CVE 번호·사안 키), 열 기사, 악용 확인 여부
 */
public record AccountAlertLog(long accountId, String kind, String subject, Long articleId, boolean isExploitConfirmed) {
}
