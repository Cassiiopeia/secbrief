package kr.suhsaechan.secbrief.advisory.paper;

/**
 * 논문 요약 상태 4개 (paper.summary_status 값 = 이름): PENDING 대기, DONE 완료, FAILED 3회 실패(제목·링크만), NO_ABSTRACT 초록 없음(제목·링크만)
 */
public enum PaperSummaryStatus {
    PENDING,
    DONE,
    FAILED,
    NO_ABSTRACT
}
