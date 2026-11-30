package kr.suhsaechan.secbrief.advisory.dto;

/**
 * 기사가 속한 같은 사건 묶음 (#163): 묶음 번호, 묶음 기사 수 (이 기사 포함, 앱은 "관련 보도 {기사 수 - 1}건")
 */
public record ArticleStorySummaryResponse(Long id, int articleCount) {
}
