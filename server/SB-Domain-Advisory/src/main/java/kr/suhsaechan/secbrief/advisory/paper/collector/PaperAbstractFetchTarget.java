package kr.suhsaechan.secbrief.advisory.paper.collector;

/**
 * 초록을 다시 받을 논문 1건: 원문 제목, 공식 출판처 링크, DOI (없으면 null)
 */
public record PaperAbstractFetchTarget(String title, String landingUrl, String doi) {
}
