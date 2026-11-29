package kr.suhsaechan.secbrief.advisory.catalog.proposal;

/**
 * 새 분류 후보 상태 4개: PENDING 대기, APPROVED 새 항목으로 만듦, MERGED 기존 항목 별칭으로 합침, IGNORED 무시 (다시 올리지 않음)
 */
public enum CatalogProposalStatus {
    PENDING,
    APPROVED,
    MERGED,
    IGNORED
}
