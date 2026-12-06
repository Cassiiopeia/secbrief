package kr.suhsaechan.secbrief.application.admin.account;

import kr.suhsaechan.secbrief.member.account.CveResponseCounts;

/**
 * 앱 계정 숫자 카드: 전체·Apple·Google·카카오 계정 수, 알림 연결 기기 수, 30일 안 장기 미사용 삭제 예정 수, CVE 대응 기록 상태별 건수(#243)
 */
public record AdminAppAccountSummary(long accountCount, long appleAccountCount, long googleAccountCount,
                                     long kakaoAccountCount,
                                     long linkedPushDeviceCount, long deletionScheduledCount,
                                     CveResponseCounts cveResponseCounts) {
}
