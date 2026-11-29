package kr.suhsaechan.secbrief.advisory.story.proposal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryMember;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchReason;
import kr.suhsaechan.secbrief.common.entity.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 묶음 후보 1개 (#163): 새로 판정한 기사 <-> 맞춰 본 기사, 이유·점수, 상태, 결과 묶음, 처음·마지막 본 때, 처리한 때
 * 모양은 catalog_proposal(#144) 과 같음: 근거 기사는 story_proposal_article
 */
@Entity
@Table(name = "story_proposal")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoryProposal extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long subjectArticleId;

    @Column(nullable = false)
    private Long targetArticleId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private StoryMatchReason matchReason;

    @Column(nullable = false, precision = 4, scale = 3)
    private BigDecimal matchScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private StoryProposalStatus status;

    private Long resolvedStoryId;

    @Column(nullable = false)
    private Instant firstSeenAt;

    @Column(nullable = false)
    private Instant lastSeenAt;

    private Instant resolvedAt;

    /** 새 후보 (대기) */
    public static StoryProposal create(long subjectArticleId, long targetArticleId, StoryMatchReason matchReason,
                                       double matchScore, Instant seenAt) {
        StoryProposal proposal = new StoryProposal();
        proposal.subjectArticleId = subjectArticleId;
        proposal.targetArticleId = targetArticleId;
        proposal.matchReason = matchReason;
        proposal.matchScore = ArticleStoryMember.toStoredScore(matchScore);
        proposal.status = StoryProposalStatus.PENDING;
        proposal.firstSeenAt = seenAt;
        proposal.lastSeenAt = seenAt;
        return proposal;
    }

    public void markSeen(Instant seenAt) {
        this.lastSeenAt = seenAt;
    }

    public boolean isPending() {
        return status == StoryProposalStatus.PENDING;
    }

    /** 묶음 (관리자 묶기) */
    public void approve(long storyId, Instant resolvedAt) {
        resolve(StoryProposalStatus.APPROVED, storyId, resolvedAt);
    }

    public void ignore(Instant resolvedAt) {
        resolve(StoryProposalStatus.IGNORED, null, resolvedAt);
    }

    private void resolve(StoryProposalStatus resolvedStatus, Long storyId, Instant resolvedAt) {
        this.status = resolvedStatus;
        this.resolvedStoryId = storyId;
        this.resolvedAt = resolvedAt;
    }
}
