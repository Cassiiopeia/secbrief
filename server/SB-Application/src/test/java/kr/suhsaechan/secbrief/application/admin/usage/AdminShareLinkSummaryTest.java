package kr.suhsaechan.secbrief.application.admin.usage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 공유 링크 30일 요약: 비율 분모는 사람 방문 수 (봇 제외), 방문이 없으면 비율 0
 */
class AdminShareLinkSummaryTest {

    @Test
    void calculatesRatesAgainstPageViews() {
        AdminShareLinkSummary summary = AdminShareLinkSummary.from(List.of(
                row(ApiUsageGroup.SHARE_PAGE_VIEW, 200),
                row(ApiUsageGroup.SHARE_PAGE_IN_APP_BROWSER, 150),
                row(ApiUsageGroup.SHARE_OPEN_APP_CLICK, 50),
                row(ApiUsageGroup.SHARE_STORE_CLICK, 3),
                row(ApiUsageGroup.SHARE_PREVIEW_BOT, 40)));

        assertThat(summary.pageViewCount()).isEqualTo(200);
        assertThat(summary.inAppBrowserRatePercent()).isEqualTo(75);
        assertThat(summary.openAppClickRatePercent()).isEqualTo(25);
        // 1.5% > 반올림 2%
        assertThat(summary.storeClickRatePercent()).isEqualTo(2);
        assertThat(summary.previewBotCount()).isEqualTo(40);
    }

    @Test
    void returnsZeroRatesWithoutPageViews() {
        AdminShareLinkSummary summary = AdminShareLinkSummary.from(List.of(row(ApiUsageGroup.SHARE_OPEN_APP_CLICK, 5)));

        assertThat(summary.openAppClickRatePercent()).isZero();
        assertThat(summary.inAppBrowserRatePercent()).isZero();
    }

    private static AdminUsageCountRow row(ApiUsageGroup usageGroup, long recent30DaysCount) {
        return new AdminUsageCountRow(usageGroup, usageGroup.getLabel(), 0, 0, recent30DaysCount);
    }
}
