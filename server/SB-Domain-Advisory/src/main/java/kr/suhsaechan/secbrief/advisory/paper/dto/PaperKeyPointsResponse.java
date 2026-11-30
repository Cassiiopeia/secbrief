package kr.suhsaechan.secbrief.advisory.paper.dto;

/**
 * 논문 핵심 3개: 무엇을(문제), 어떻게(방법), 결과
 */
public record PaperKeyPointsResponse(String problem, String approach, String result) {
}
