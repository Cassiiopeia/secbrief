package kr.suhsaechan.secbrief.application.account;

import java.util.List;

/**
 * GET /api/v1/me/saved-articles: 최신 저장순 최대 300 (지워진·철회된 기사는 빠짐)
 */
public record SavedArticleCardListResponse(List<SavedArticleCardResponse> articles) {
}
