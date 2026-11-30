package kr.suhsaechan.secbrief.application.admin.paper;

import kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus;
import kr.suhsaechan.secbrief.advisory.paper.PaperTrendStatus;

/**
 * 논문 관리자 화면 표시 이름: 요약 상태 4개, 트렌드 상태 3개 (이름 + 배지 tone)
 */
public final class AdminPaperLabels {

    private AdminPaperLabels() {
    }

    /** 요약 상태 > 표시 이름 */
    public static String ofSummaryStatus(PaperSummaryStatus status) {
        if (status == null) {
            return "-";
        }
        return switch (status) {
            case PENDING -> "요약 대기";
            case DONE -> "요약 완료";
            case FAILED -> "요약 실패";
            case NO_ABSTRACT -> "초록 없음";
        };
    }

    /** 요약 상태 > 배지 tone (admin-ui toneBadge) */
    public static String toSummaryStatusTone(PaperSummaryStatus status) {
        if (status == null) {
            return "ghost";
        }
        return switch (status) {
            case PENDING -> "info";
            case DONE -> "success";
            case FAILED -> "error";
            case NO_ABSTRACT -> "ghost";
        };
    }

    /** 트렌드 상태 > 표시 이름 */
    public static String ofTrendStatus(PaperTrendStatus status) {
        return switch (status) {
            case DRAFT -> "초안";
            case PUBLISHED -> "게시";
            case HIDDEN -> "숨김";
        };
    }

    /** 트렌드 상태 > 배지 tone */
    public static String toTrendStatusTone(PaperTrendStatus status) {
        return switch (status) {
            case DRAFT -> "info";
            case PUBLISHED -> "success";
            case HIDDEN -> "ghost";
        };
    }
}
