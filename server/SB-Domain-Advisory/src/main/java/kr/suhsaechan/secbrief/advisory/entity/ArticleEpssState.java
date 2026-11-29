package kr.suhsaechan.secbrief.advisory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 기사의 EPSS 값 (article 열 3개, FIRST.org 공개 API 원문 값): 점수 0~1, 백분위 0~1, 기준일 (#153)
 * CVE 가 없거나 FIRST 가 값을 주지 않으면 모두 null
 */
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ArticleEpssState {

    @Column(name = "epss_score", precision = 6, scale = 5)
    private BigDecimal score;

    @Column(name = "epss_percentile", precision = 6, scale = 5)
    private BigDecimal percentile;

    @Column(name = "epss_scored_on")
    private LocalDate scoredOn;

    static ArticleEpssState empty() {
        return new ArticleEpssState();
    }

    public boolean hasScore() {
        return score != null && scoredOn != null;
    }

    void apply(BigDecimal newScore, BigDecimal newPercentile, LocalDate newScoredOn) {
        this.score = newScore;
        this.percentile = newPercentile;
        this.scoredOn = newScoredOn;
    }
}
