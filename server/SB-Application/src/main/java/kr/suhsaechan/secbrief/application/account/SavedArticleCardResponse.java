package kr.suhsaechan.secbrief.application.account;

import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;

/**
 * 저장한 소식 목록 1행: 저장 시각 + 목록과 같은 기사 카드
 */
public record SavedArticleCardResponse(Instant savedAt, ArticleResponse article) {
}
