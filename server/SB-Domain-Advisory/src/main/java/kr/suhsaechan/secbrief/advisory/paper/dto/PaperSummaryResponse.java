package kr.suhsaechan.secbrief.advisory.paper.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummary;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus;

/**
 * 논문 카드 1개 (목록·트렌드 대표 논문·묶음 알림 상세 공통): 제목(한국어·원문), 한 줄 요약, 저자, 학회·학술지, 출처, 날짜, 분야, 출판처 링크
 * 초록 원문은 싣지 않음. 요약이 없으면 oneLine·translatedTitle 은 null (앱은 원문 제목 + 출판처 링크)
 */
public record PaperSummaryResponse(
        long id,
        String title,
        String translatedTitle,
        String oneLine,
        String authorNames,
        String venueName,
        String sourceCode,
        String sourceName,
        Instant publishedAt,
        @JsonProperty("isPublishedAtEstimated") boolean isPublishedAtEstimated,
        String topicCode,
        String landingUrl,
        // 요약 대기 중 (PENDING 일 때만 true, 실패·초록 없음은 false)
        @JsonProperty("isSummaryPending") boolean isSummaryPending
) {

    public static PaperSummaryResponse from(Paper paper) {
        return new PaperSummaryResponse(paper.getId(), paper.getTitle(), paper.getTranslatedTitle(),
                paper.findSummary().map(PaperSummary::oneLine).orElse(null), paper.getAuthorNames(), paper.getVenueName(),
                paper.getSource().getCode(), paper.getSource().getDisplayName(), paper.getPublishedAt(),
                paper.isPublishedAtEstimated(), paper.getTopicCode(), paper.getLandingUrl(),
                paper.getSummaryStatus() == PaperSummaryStatus.PENDING);
    }
}
