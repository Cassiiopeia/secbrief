package kr.suhsaechan.secbrief.advisory.story;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import kr.suhsaechan.secbrief.common.entity.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 같은 사건 묶음 1개 (#163): 대표 기사, 대표 고정 여부, 기사 수, 첫·마지막 게시일
 * 구성원은 article_story_member, 값은 구성원이 바뀔 때 ArticleStoryWriter 가 다시 계산
 */
@Entity
@Table(name = "article_story")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ArticleStory extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long leadArticleId;

    // 관리자가 대표를 골랐으면 true (자동으로 다시 고르지 않음)
    @Column(nullable = false)
    private boolean isLeadFixed;

    @Column(nullable = false)
    private int articleCount;

    @Column(nullable = false)
    private Instant firstPublishedAt;

    @Column(nullable = false)
    private Instant lastPublishedAt;

    public static ArticleStory create(long leadArticleId, Instant firstPublishedAt, Instant lastPublishedAt) {
        ArticleStory story = new ArticleStory();
        story.leadArticleId = leadArticleId;
        story.articleCount = 0;
        story.firstPublishedAt = firstPublishedAt;
        story.lastPublishedAt = lastPublishedAt;
        return story;
    }

    /** 구성원 값 다시 반영: 기사 수·기간 + (고정이 아니면) 대표 */
    public void refresh(int articleCount, Instant firstPublishedAt, Instant lastPublishedAt, long automaticLeadArticleId,
                        boolean isLeadStillMember) {
        this.articleCount = articleCount;
        this.firstPublishedAt = firstPublishedAt;
        this.lastPublishedAt = lastPublishedAt;
        if (!isLeadFixed || !isLeadStillMember) {
            this.leadArticleId = automaticLeadArticleId;
            this.isLeadFixed = false;
        }
    }

    /** 관리자가 대표 지정 (고정) */
    public void fixLead(long leadArticleId) {
        this.leadArticleId = leadArticleId;
        this.isLeadFixed = true;
    }
}
