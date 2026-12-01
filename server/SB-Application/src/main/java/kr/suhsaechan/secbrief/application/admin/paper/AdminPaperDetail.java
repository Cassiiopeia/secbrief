package kr.suhsaechan.secbrief.application.admin.paper;

import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummary;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus;

/**
 * 논문 상세 (관리자): 서지·링크·요약·실패 사유·분야·숨김 + 초록 보관 여부 (초록 원문은 싣지 않음)
 */
public record AdminPaperDetail(
        long id,
        String title,
        String translatedTitle,
        String authorNames,
        int authorCount,
        String venueName,
        String sourceCode,
        String sourceName,
        String doi,
        Instant publishedAt,
        boolean isPublishedAtEstimated,
        Instant collectedAt,
        String landingUrl,
        String publishedVersionUrl,
        String publishedVersionVenueName,
        String contentLicenseUrl,
        PaperSummaryStatus summaryStatus,
        int summaryAttemptCount,
        String summaryFailureReason,
        // 요약 완료일 때만 (그 밖은 null)
        PaperSummary summary,
        Instant summarizedAt,
        Instant titleClassifiedAt,
        String topicCode,
        String topicName,
        boolean isTopicSetByAdmin,
        Instant hiddenAt,
        // 초록이 남아 있는지 (다시 요약 가능), CC0 라 요약 뒤에도 보관하는지
        boolean hasAbstractText,
        boolean isAbstractRetained,
        // 초록이 없어도 출처에서 다시 받아 요약할 수 있는지 (#221)
        boolean canRefetchAbstract
) {

    public static AdminPaperDetail of(Paper paper, String topicName, boolean canRefetchAbstract) {
        return new AdminPaperDetail(paper.getId(), paper.getTitle(), paper.getTranslatedTitle(), paper.getAuthorNames(),
                paper.getAuthorCount(), paper.getVenueName(), paper.getSource().getCode(), paper.getSource().getDisplayName(),
                paper.getDoi(), paper.getPublishedAt(), paper.isPublishedAtEstimated(), paper.getCollectedAt(),
                paper.getLandingUrl(), paper.getPublishedVersionUrl(), paper.getPublishedVersionVenueName(),
                paper.getContentLicenseUrl(), paper.getSummaryStatus(), paper.getSummaryAttemptCount(),
                paper.getSummaryFailureReason(), paper.findSummary().orElse(null), paper.getSummarizedAt(),
                paper.getTitleClassifiedAt(), paper.getTopicCode(), topicName, paper.isTopicSetByAdmin(),
                paper.getHiddenAt(), paper.hasAbstractText(), paper.isAbstractRetained(), canRefetchAbstract);
    }

    public String displayTitle() {
        return translatedTitle != null ? translatedTitle : title;
    }

    public boolean isHidden() {
        return hiddenAt != null;
    }

    public String summaryStatusLabel() {
        return AdminPaperLabels.ofSummaryStatus(summaryStatus);
    }

    /** 다시 요약 버튼을 보일지: 초록이 남아 있거나 출처에서 다시 받을 수 있음 */
    public boolean canRequestResummary() {
        return hasAbstractText || canRefetchAbstract;
    }

    public String summaryStatusTone() {
        return AdminPaperLabels.toSummaryStatusTone(summaryStatus);
    }

    /** 초록 상태 표시: 보관 중(CC0) · 요약 전까지 보관 · 없음 */
    public String abstractStateLabel() {
        if (!hasAbstractText) {
            return "초록 없음";
        }
        return isAbstractRetained ? "초록 보관 중 (CC0)" : "초록 보관 중 (요약 뒤 지움)";
    }
}
