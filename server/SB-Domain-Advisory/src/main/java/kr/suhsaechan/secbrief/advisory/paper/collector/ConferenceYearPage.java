package kr.suhsaechan.secbrief.advisory.paper.collector;

/**
 * 받은 학회 연도 페이지 1개: 연도·주소, 본문
 */
public record ConferenceYearPage(ConferenceYearUrl yearUrl, byte[] body) {
}
