package kr.suhsaechan.secbrief.application.admin.paper;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.paper.PaperTrendStatus;

/**
 * 주간 트렌드 1행 (주 x 분야): 분야, 이번 주·지난주 건수, 상태, 단락, 대표 논문, 만든·게시 시각, 마지막 편집자
 */
public record AdminPaperTrendRow(
        long id,
        String topicCode,
        String topicName,
        int paperCount,
        int previousWeekCount,
        PaperTrendStatus status,
        String trendSummary,
        List<AdminPaperLink> representativePapers,
        Instant generatedAt,
        Instant publishedAt,
        String editedBy
) {

    public String statusLabel() {
        return AdminPaperLabels.ofTrendStatus(status);
    }

    public String statusTone() {
        return AdminPaperLabels.toTrendStatusTone(status);
    }

    /** 지난주 대비 증감 (+3, -2, 0) */
    public String countChangeText() {
        int change = paperCount - previousWeekCount;
        return change > 0 ? "+" + change : String.valueOf(change);
    }

    public boolean hasTrendSummary() {
        return trendSummary != null;
    }

    public boolean isPublished() {
        return status == PaperTrendStatus.PUBLISHED;
    }

    public boolean isHidden() {
        return status == PaperTrendStatus.HIDDEN;
    }
}
