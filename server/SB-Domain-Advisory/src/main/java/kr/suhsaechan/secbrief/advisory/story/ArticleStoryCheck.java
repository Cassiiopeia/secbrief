package kr.suhsaechan.secbrief.advisory.story;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 묶기 판정을 마친 기사 1건 (다시 판정하지 않음, 관리자 "판정 다시 하기" 가 지움)
 */
@Entity
@Table(name = "article_story_check")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ArticleStoryCheck {

    @Id
    private Long articleId;

    @Column(nullable = false)
    private Instant checkedAt;

    public static ArticleStoryCheck of(long articleId, Instant checkedAt) {
        ArticleStoryCheck check = new ArticleStoryCheck();
        check.articleId = articleId;
        check.checkedAt = checkedAt;
        return check;
    }
}
