package kr.suhsaechan.secbrief.application.admin.paper;

import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus;

/**
 * 논문 목록 1행: 제목(표시·원문), 출처, 출판처, 분야, 요약 상태·시도·실패 사유, 숨김, 게시·수집 시각, 공식 링크
 */
public record AdminPaperRow(
        long id,
        String displayTitle,
        String title,
        String sourceCode,
        String sourceName,
        String venueName,
        String topicCode,
        String topicName,
        PaperSummaryStatus summaryStatus,
        int summaryAttemptCount,
        String summaryFailureReason,
        boolean isHidden,
        Instant publishedAt,
        Instant collectedAt,
        String landingUrl
) {

    public String summaryStatusLabel() {
        return AdminPaperLabels.ofSummaryStatus(summaryStatus);
    }

    public String summaryStatusTone() {
        return AdminPaperLabels.toSummaryStatusTone(summaryStatus);
    }

    public boolean hasTranslatedTitle() {
        return !displayTitle.equals(title);
    }
}
