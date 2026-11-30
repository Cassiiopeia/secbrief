package kr.suhsaechan.secbrief.application.admin.story;

import java.math.BigDecimal;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.story.StoryJoinSource;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchReason;
import kr.suhsaechan.secbrief.application.admin.label.AdminDisplayLabels;

/**
 * 묶음 기사 1행: 기사 id·제목(번역 우선)·종류·게시자·게시일·원문 링크, 묶인 이유·점수·묶은 쪽, 대표인지
 */
public record AdminStoryArticleRow(long articleId, String title, ArticleKind kind, String publisherName, Instant publishedAt,
                                   String originalUrl, StoryMatchReason matchReason, BigDecimal matchScore,
                                   StoryJoinSource joinedBy, boolean isLead) {

    public String kindLabel() {
        return AdminDisplayLabels.ofArticleKind(kind);
    }

    public String matchReasonLabel() {
        return AdminDisplayLabels.ofStoryMatchReason(matchReason);
    }

    public boolean isAutoJoined() {
        return joinedBy == StoryJoinSource.AUTO;
    }
}
