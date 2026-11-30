package kr.suhsaechan.secbrief.application.admin.briefing.quality;

/**
 * 비율 계산 (%, 소수 첫째 자리, 분모 0 이면 0): 품질 점검 숫자·출처별 표 공통
 */
final class AdminBriefingQualityPercent {

    private AdminBriefingQualityPercent() {
    }

    static double of(long part, long total) {
        return total == 0 ? 0 : Math.round(part * 1000.0 / total) / 10.0;
    }
}
