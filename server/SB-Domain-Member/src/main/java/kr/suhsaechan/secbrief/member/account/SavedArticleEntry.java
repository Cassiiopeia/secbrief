package kr.suhsaechan.secbrief.member.account;

import java.time.Instant;

/**
 * 저장한 소식 1건: 기사 번호, 저장 시각
 */
public record SavedArticleEntry(long articleId, Instant savedAt) {
}
