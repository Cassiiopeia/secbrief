package kr.suhsaechan.secbrief.advisory.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import kr.suhsaechan.secbrief.advisory.entity.ArticleEpssState;
import kr.suhsaechan.secbrief.advisory.epss.EpssApiClient;

/**
 * EPSS 응답 (#153): FIRST 원문 값 점수·백분위(0~1), 기준일, 출처 링크 (값이 없으면 응답에서 null)
 */
public record ArticleEpssResponse(BigDecimal score, BigDecimal percentile, LocalDate scoredOn, String sourceUrl) {

    public static ArticleEpssResponse fromOrNull(ArticleEpssState epssState) {
        if (!epssState.hasScore()) {
            return null;
        }
        return new ArticleEpssResponse(epssState.getScore(), epssState.getPercentile(), epssState.getScoredOn(),
                EpssApiClient.EPSS_SOURCE_URL);
    }
}
