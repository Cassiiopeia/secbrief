package kr.suhsaechan.secbrief.advisory.story;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 묶음 구성원 1건: 기사 1건 > 묶음 1개 (기사 id 가 키), 묶인 이유·점수·묶은 쪽·시각
 */
@Entity
@Table(name = "article_story_member")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ArticleStoryMember {

    // match_score 열 소수 자릿수 (numeric(4, 3))
    private static final int MATCH_SCORE_SCALE = 3;

    @Id
    private Long articleId;

    @Column(nullable = false)
    private Long storyId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private StoryMatchReason matchReason;

    @Column(nullable = false, precision = 4, scale = 3)
    private BigDecimal matchScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private StoryJoinSource joinedBy;

    @Column(nullable = false)
    private Instant joinedAt;

    public static ArticleStoryMember create(long articleId, long storyId, StoryMatchReason matchReason, double matchScore,
                                            StoryJoinSource joinedBy, Instant joinedAt) {
        ArticleStoryMember member = new ArticleStoryMember();
        member.articleId = articleId;
        member.storyId = storyId;
        member.matchReason = matchReason;
        member.matchScore = toStoredScore(matchScore);
        member.joinedBy = joinedBy;
        member.joinedAt = joinedAt;
        return member;
    }

    /** 다른 묶음으로 옮김 (묶음 합치기) */
    public void moveTo(long targetStoryId) {
        this.storyId = targetStoryId;
    }

    public boolean isAutoJoined() {
        return joinedBy == StoryJoinSource.AUTO;
    }

    /** 점수 > 저장 값 (0 ~ 1, 소수 셋째 자리) */
    public static BigDecimal toStoredScore(double score) {
        double clampedScore = Math.max(0, Math.min(1, score));
        return BigDecimal.valueOf(clampedScore).setScale(MATCH_SCORE_SCALE, RoundingMode.HALF_UP);
    }
}
