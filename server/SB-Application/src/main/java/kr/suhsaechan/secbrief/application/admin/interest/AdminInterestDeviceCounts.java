package kr.suhsaechan.secbrief.application.admin.interest;

/**
 * 알림 켠 기기 수, 그중 관심 기술을 1개 이상 고른 기기 수
 */
public record AdminInterestDeviceCounts(long deviceCount, long interestDeviceCount) {
}
