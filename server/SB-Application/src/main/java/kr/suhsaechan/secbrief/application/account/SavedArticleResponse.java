package kr.suhsaechan.secbrief.application.account;

import java.time.Instant;
import kr.suhsaechan.secbrief.member.account.SavedArticleEntry;

/**
 * 저장한 소식 1건: 기사 번호, 저장 시각
 */
public record SavedArticleResponse(long articleId, Instant savedAt) {

    public static SavedArticleResponse from(SavedArticleEntry savedArticle) {
        return new SavedArticleResponse(savedArticle.articleId(), savedArticle.savedAt());
    }
}
