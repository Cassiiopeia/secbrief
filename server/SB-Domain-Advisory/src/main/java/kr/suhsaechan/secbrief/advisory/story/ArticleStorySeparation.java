package kr.suhsaechan.secbrief.advisory.story;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 다시 묶지 않을 기사 쌍 1개: 이유(나누기·후보 무시), 자동으로 묶였던 쌍인지(자동 정확도 집계), 시각
 */
@Entity
@Table(name = "article_story_separation")
@IdClass(ArticleStorySeparationId.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ArticleStorySeparation {

    @Id
    private Long articleIdLow;

    @Id
    private Long articleIdHigh;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private StorySeparationReason reason;

    @Column(nullable = false)
    private boolean isAutoJoinedPair;

    // 나누기로 뺀 기사 (SPLIT 만, 무시는 null)
    private Long splitArticleId;

    @Column(nullable = false)
    private Instant createdAt;

    /** 나누기: 뺀 기사 <-> 남은 기사 1쌍 */
    public static ArticleStorySeparation ofSplit(long splitArticleId, long remainingArticleId, boolean isAutoJoinedPair,
                                                 Instant createdAt) {
        return create(splitArticleId, remainingArticleId, StorySeparationReason.SPLIT, isAutoJoinedPair, splitArticleId, createdAt);
    }

    /** 후보 무시: 두 기사 1쌍 */
    public static ArticleStorySeparation ofIgnored(long firstArticleId, long secondArticleId, Instant createdAt) {
        return create(firstArticleId, secondArticleId, StorySeparationReason.IGNORED, false, null, createdAt);
    }

    private static ArticleStorySeparation create(long firstArticleId, long secondArticleId, StorySeparationReason reason,
                                                 boolean isAutoJoinedPair, Long splitArticleId, Instant createdAt) {
        ArticleStorySeparationId id = ArticleStorySeparationId.of(firstArticleId, secondArticleId);
        ArticleStorySeparation separation = new ArticleStorySeparation();
        separation.articleIdLow = id.articleIdLow();
        separation.articleIdHigh = id.articleIdHigh();
        separation.reason = reason;
        separation.isAutoJoinedPair = isAutoJoinedPair;
        separation.splitArticleId = splitArticleId;
        separation.createdAt = createdAt;
        return separation;
    }
}
