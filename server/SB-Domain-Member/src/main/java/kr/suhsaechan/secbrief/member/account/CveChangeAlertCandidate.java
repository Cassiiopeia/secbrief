package kr.suhsaechan.secbrief.member.account;

/**
 * CVE 변경 알림 후보 1건: 계정, CVE, 그 기사, 알릴 변경 수, 마지막으로 알린 변경 번호(이후가 새 변경), 가장 큰 새 변경 번호
 */
public record CveChangeAlertCandidate(long accountId, String cveId, long articleId, int changeCount,
                                      long alertedChangeId, long latestChangeId) {
}
