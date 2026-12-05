package kr.suhsaechan.secbrief.advisory.dto;

import java.util.List;

/**
 * 번호로 고른 기사 카드 묶음 (GET /api/v1/articles/by-ids, #127): 목록 항목과 같은 카드, 요청 순서
 */
public record ArticleCardListResponse(List<ArticleResponse> articles) {
}
