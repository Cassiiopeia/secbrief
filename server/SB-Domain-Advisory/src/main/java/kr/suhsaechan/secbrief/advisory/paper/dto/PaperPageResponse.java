package kr.suhsaechan.secbrief.advisory.paper.dto;

import java.util.List;

/**
 * 논문 목록 1쪽: 카드 목록, 다음 쪽 커서 (마지막 쪽이면 null)
 */
public record PaperPageResponse(List<PaperSummaryResponse> items, String nextCursor) {
}
