package kr.suhsaechan.secbrief.advisory.story.proposal;

/**
 * 묶음 후보 상태 4개 (#144 CatalogProposalStatus 와 같은 값): PENDING 대기, APPROVED 묶음, MERGED 다른 처리로 이미 같은 묶음, IGNORED 무시 (다시 올리지 않음)
 */
public enum StoryProposalStatus {
    PENDING,
    APPROVED,
    MERGED,
    IGNORED
}
