package kr.suhsaechan.secbrief.application.admin.briefing.quality;

/**
 * 의심 사유별 1행 (최근 4주 점검 기록): 사유 이름, 그 사유가 나온 점검 수
 */
public record AdminBriefingQualityKindRow(String label, long checkCount) {
}
