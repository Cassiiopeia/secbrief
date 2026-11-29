package kr.suhsaechan.secbrief.application.admin.usage;

import java.util.List;

/**
 * 공유 링크 최근 30일 요약: 사람 방문 수, 인앱 브라우저 비율, 방문 대비 앱 열기·스토어 누름 비율 (%), 미리보기 봇 수
 */
public record AdminShareLinkSummary(long pageViewCount, long inAppBrowserRatePercent, long openAppClickRatePercent,
                                    long storeClickRatePercent, long previewBotCount) {

    /**
     * 일별 표(SHARE_LINK 묶음) > 30일 요약
     */
    public static AdminShareLinkSummary from(List<AdminUsageCountRow> shareLinkRows) {
        long pageViewCount = sumRecent30Days(shareLinkRows, ApiUsageGroup.SHARE_PAGE_VIEW);
        return new AdminShareLinkSummary(pageViewCount,
                toPercent(sumRecent30Days(shareLinkRows, ApiUsageGroup.SHARE_PAGE_IN_APP_BROWSER), pageViewCount),
                toPercent(sumRecent30Days(shareLinkRows, ApiUsageGroup.SHARE_OPEN_APP_CLICK), pageViewCount),
                toPercent(sumRecent30Days(shareLinkRows, ApiUsageGroup.SHARE_STORE_CLICK), pageViewCount),
                sumRecent30Days(shareLinkRows, ApiUsageGroup.SHARE_PREVIEW_BOT));
    }

    private static long sumRecent30Days(List<AdminUsageCountRow> rows, ApiUsageGroup usageGroup) {
        return rows.stream().filter(row -> row.usageGroup() == usageGroup)
                .mapToLong(AdminUsageCountRow::recent30DaysCount).sum();
    }

    private static long toPercent(long count, long totalCount) {
        return totalCount == 0 ? 0 : Math.round(count * 100.0 / totalCount);
    }
}
