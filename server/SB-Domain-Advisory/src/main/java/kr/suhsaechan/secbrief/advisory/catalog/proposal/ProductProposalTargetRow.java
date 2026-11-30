package kr.suhsaechan.secbrief.advisory.catalog.proposal;

/**
 * 제품 후보 모으기 대상 1행: 기사 id, 출처 code, 제목 속 이름
 */
public record ProductProposalTargetRow(Long articleId, String sourceCode, String subjectName) {
}
