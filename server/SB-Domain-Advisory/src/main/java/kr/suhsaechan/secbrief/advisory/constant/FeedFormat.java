package kr.suhsaechan.secbrief.advisory.constant;

/**
 * 출처 수집 방식: 수집기 선택 기준 (형식마다 수집기 1개)
 */
public enum FeedFormat {
    RSS,
    CISA_KEV_JSON,
    NVD_API,
    GHSA_API,
    // 논문 출처 7종 (#193, source.kind PAPER 전용: 기사 수집기와 섞이지 않음)
    ARXIV_RSS,
    IACR_OAI,
    CROSSREF_API,
    KCI_API,
    USENIX_SESSIONS,
    IEEE_SP_ACCEPTED,
    NDSS_ACCEPTED;

    /** 논문 출처 수집 방식인지 (기사 수집 경로에서 뺌) */
    public boolean isPaperFormat() {
        return ordinal() >= ARXIV_RSS.ordinal();
    }
}
