package kr.suhsaechan.secbrief.advisory.paper.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummary;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus;

/**
 * 논문 상세: 카드 값 + 핵심 3개(무엇을·어떻게·결과), 키워드, DOI, 출판본 링크, 라이선스, 요약 상태
 * 초록 원문·PDF 는 싣지 않음 (자세히는 landingUrl 의 공식 출판처에서)
 */
public record PaperDetailResponse(
        long id,
        String title,
        String translatedTitle,
        String oneLine,
        PaperKeyPointsResponse keyPoints,
        List<String> keywords,
        String authorNames,
        int authorCount,
        String venueName,
        String sourceCode,
        String sourceName,
        Instant publishedAt,
        @JsonProperty("isPublishedAtEstimated") boolean isPublishedAtEstimated,
        String topicCode,
        String doi,
        String landingUrl,
        // 프리프린트의 학회·학술지 출판본 (없으면 null)
        PaperPublishedVersionResponse publishedVersion,
        String contentLicenseUrl,
        // PENDING 대기, DONE 완료, FAILED 실패, NO_ABSTRACT 초록 없음
        PaperSummaryStatus summaryStatus,
        @JsonProperty("isSummaryPending") boolean isSummaryPending,
        Instant summarizedAt
) {

    public static PaperDetailResponse from(Paper paper) {
        PaperSummary summary = paper.findSummary().orElse(null);
        return new PaperDetailResponse(paper.getId(), paper.getTitle(), paper.getTranslatedTitle(),
                summary == null ? null : summary.oneLine(),
                summary == null ? null : new PaperKeyPointsResponse(summary.problem(), summary.approach(), summary.result()),
                summary == null ? List.of() : summary.keywords(),
                paper.getAuthorNames(), paper.getAuthorCount(), paper.getVenueName(), paper.getSource().getCode(),
                paper.getSource().getDisplayName(), paper.getPublishedAt(), paper.isPublishedAtEstimated(),
                paper.getTopicCode(), paper.getDoi(), paper.getLandingUrl(),
                paper.getPublishedVersionUrl() == null
                        ? null
                        : new PaperPublishedVersionResponse(paper.getPublishedVersionUrl(), paper.getPublishedVersionVenueName()),
                paper.getContentLicenseUrl(), paper.getSummaryStatus(),
                paper.getSummaryStatus() == PaperSummaryStatus.PENDING, paper.getSummarizedAt());
    }
}
