package kr.suhsaechan.secbrief.application.health.source;

/**
 * 기준선 재료 1칸: 서울 요일(ISO 1 월 ~ 7 일) x 시(0~23)의 게시 건수
 */
public record PublishedHourCount(int isoDayOfWeek, int hourOfDay, long articleCount) {
}
