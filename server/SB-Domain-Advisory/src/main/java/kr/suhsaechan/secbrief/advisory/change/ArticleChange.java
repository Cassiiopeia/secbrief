package kr.suhsaechan.secbrief.advisory.change;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactPolicy;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 원문 변경 이력 1건: 기사, 종류, 이전·지금 값(원문 그대로, 없던 값은 null), 출처, 원문 수정 시각, 첫 채우기 여부, 감지 시각 (#153)
 * 기사를 지우면 함께 지워짐 (on delete cascade)
 */
@Entity
@Table(name = "article_change")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ArticleChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long articleId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ArticleChangeKind changeKind;

    @Column(length = SourceFactPolicy.MAXIMUM_VALUE_LENGTH)
    private String previousValue;

    @Column(length = SourceFactPolicy.MAXIMUM_VALUE_LENGTH)
    private String currentValue;

    @Column(nullable = false, length = 32)
    private String sourceCode;

    private Instant sourceModifiedAt;

    // 사실 값이 없던 예전 기사의 첫 채우기: 화면·목록 표시에서 뺌
    @Column(nullable = false)
    private boolean isBackfill;

    @Column(nullable = false)
    private Instant detectedAt;

    public static ArticleChange of(Long articleId, ArticleValueChange valueChange, String sourceCode,
                                   Instant sourceModifiedAt, boolean isBackfill, Instant detectedAt) {
        ArticleChange articleChange = new ArticleChange();
        articleChange.articleId = articleId;
        articleChange.changeKind = valueChange.kind();
        articleChange.previousValue = valueChange.previousValue();
        articleChange.currentValue = valueChange.currentValue();
        articleChange.sourceCode = sourceCode;
        articleChange.sourceModifiedAt = sourceModifiedAt;
        articleChange.isBackfill = isBackfill;
        articleChange.detectedAt = detectedAt;
        return articleChange;
    }
}
