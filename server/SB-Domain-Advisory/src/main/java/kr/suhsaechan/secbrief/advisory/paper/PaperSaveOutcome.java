package kr.suhsaechan.secbrief.advisory.paper;

/**
 * 논문 1건 저장 결과 3개: CREATED 새 논문, MERGED 다른 출처의 같은 논문에 합침(초록·출판본 링크), DUPLICATE 이미 있음
 */
public enum PaperSaveOutcome {
    CREATED,
    MERGED,
    DUPLICATE
}
