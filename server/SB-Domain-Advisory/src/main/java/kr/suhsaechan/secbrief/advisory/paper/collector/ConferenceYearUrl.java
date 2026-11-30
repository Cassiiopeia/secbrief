package kr.suhsaechan.secbrief.advisory.paper.collector;

/**
 * 연도를 채운 학회 페이지 주소: 연도(4자리), 주소
 */
public record ConferenceYearUrl(int year, String url) {
}
