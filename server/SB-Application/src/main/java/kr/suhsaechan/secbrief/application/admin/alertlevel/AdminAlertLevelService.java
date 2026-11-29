package kr.suhsaechan.secbrief.application.admin.alertlevel;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.dto.AlertLevelDashboardResponse;
import kr.suhsaechan.secbrief.advisory.indicator.InternationalAlertIndicatorStore;
import kr.suhsaechan.secbrief.advisory.service.AlertLevelQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 경보 관제판 관리자 화면 (#129): 앱 경보단계 화면과 같은 조회 + 해외 지표 마지막 실패 (대시보드 확인할 일도 씀)
 */
@Service
@RequiredArgsConstructor
public class AdminAlertLevelService {

    private final AlertLevelQueryService alertLevelQueryService;
    private final InternationalAlertIndicatorStore internationalAlertIndicatorStore;

    public AdminAlertLevelOverview loadOverview() {
        AlertLevelDashboardResponse dashboard = alertLevelQueryService.findDashboard();
        List<AdminIndicatorStatusRow> indicatorRows = dashboard.internationalIndicators().stream()
                .map(indicator -> AdminIndicatorStatusRow.of(indicator,
                        internationalAlertIndicatorStore.findLatestFailure(indicator.code()).orElse(null)))
                .toList();
        long unparsedTitleCount = dashboard.changes().stream().filter(change -> change.toLevel() == null).count();
        return new AdminAlertLevelOverview(dashboard.current(), dashboard.changes(), unparsedTitleCount, indicatorRows,
                dashboard.sourceUrl());
    }
}
