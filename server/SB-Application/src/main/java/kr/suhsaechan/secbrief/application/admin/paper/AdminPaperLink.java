package kr.suhsaechan.secbrief.application.admin.paper;

/**
 * 논문 링크 1개 (트렌드 대표 논문): id, 표시 제목, 공식 링크, 숨김
 */
public record AdminPaperLink(long id, String displayTitle, String landingUrl, boolean isHidden) {
}
