package kr.suhsaechan.secbrief.application.account;

import java.time.Instant;

/**
 * 기기에 저장한 소식 1건: 기사 번호, 저장 시각 (ISO-8601 UTC, 없으면 로그인 시각)
 */
public record SavedArticleRequest(Long articleId, Instant savedAt) {
}
