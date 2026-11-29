package kr.suhsaechan.secbrief.application.admin.story;

import java.math.BigDecimal;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchReason;
import kr.suhsaechan.secbrief.advisory.story.proposal.StoryProposalStatus;
import kr.suhsaechan.secbrief.application.admin.label.AdminDisplayLabels;

/**
 * 묶음 후보 1행: 새 기사 <-> 맞춰 본 기사 (제목·게시자·게시일·원문 링크), 이유·점수, 상태·결과 묶음, 마지막으로 본 때, 처리한 때
 */
public record AdminStoryProposalRow(long id, ProposalArticle subjectArticle, ProposalArticle targetArticle,
                                    StoryMatchReason matchReason, BigDecimal matchScore, StoryProposalStatus status,
                                    Long resolvedStoryId, Instant lastSeenAt, Instant resolvedAt) {

    public String matchReasonLabel() {
        return AdminDisplayLabels.ofStoryMatchReason(matchReason);
    }

    /** 후보의 기사 1건 */
    public record ProposalArticle(long articleId, String title, String publisherName, Instant publishedAt, String originalUrl) {
    }
}
