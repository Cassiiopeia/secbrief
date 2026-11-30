package kr.suhsaechan.secbrief.application.admin.dashboard;

import java.util.List;
import kr.suhsaechan.secbrief.application.admin.alertlevel.AdminAlertLevelOverview;
import kr.suhsaechan.secbrief.application.admin.alertlevel.AdminAlertLevelService;
import kr.suhsaechan.secbrief.application.admin.alertlevel.AdminIndicatorStatusRow;
import kr.suhsaechan.secbrief.application.admin.log.AdminLogQueryService;
import kr.suhsaechan.secbrief.application.admin.sourcechange.AdminSourceChangeService;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountRow;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountService;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.application.ai.AiDailyBudgetGuard;
import kr.suhsaechan.secbrief.application.feedback.admin.AdminFeedbackService;
import kr.suhsaechan.secbrief.common.review.query.ReviewQueueOverview;
import kr.suhsaechan.secbrief.common.review.query.ReviewQueueQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 대시보드 확인할 일 신호 모으기 (#129): 예산 확인 > 경보 관제판(해외 지표·경보단계 제목) > 오늘 푸시 실패 수 > 새 제보 수(#149) > 서버 오류 로그 수(#150) > 원문 변경 추적 (#153) > 검토할 일(#168, 출처 이상 감지 #167 포함)
 */
@Service
@RequiredArgsConstructor
public class AdminOperationSignalService {

    // 오늘 푸시 실패: 발송 실패 + 접수증 전달 실패 (무효 기기 삭제는 정상 정리라 뺌)
    private static final List<ApiUsageGroup> PUSH_FAILURE_GROUPS =
            List.of(ApiUsageGroup.PUSH_FAILED, ApiUsageGroup.PUSH_RECEIPT_FAILED);

    private final AiDailyBudgetGuard aiDailyBudgetGuard;
    private final AdminAlertLevelService adminAlertLevelService;
    private final AdminUsageCountService adminUsageCountService;
    private final AdminFeedbackService adminFeedbackService;
    private final AdminLogQueryService adminLogQueryService;
    private final AdminSourceChangeService adminSourceChangeService;
    private final ReviewQueueQueryService reviewQueueQueryService;

    public AdminOperationSignals loadSignals() {
        AdminAlertLevelOverview alertLevelOverview = adminAlertLevelService.loadOverview();
        ReviewQueueOverview reviewQueueOverview = reviewQueueQueryService.loadOverview();
        return new AdminOperationSignals(aiDailyBudgetGuard.isBudgetExhausted(),
                alertLevelOverview.indicatorRows().stream().filter(AdminIndicatorStatusRow::isFailing)
                        .map(AdminIndicatorStatusRow::code).toList(),
                alertLevelOverview.isLatestLevelUnparsed(),
                adminUsageCountService.summarize(PUSH_FAILURE_GROUPS).stream()
                        .mapToLong(AdminUsageCountRow::todayCount).sum(),
                adminFeedbackService.countNewReports(),
                adminLogQueryService.countRecentErrorEntries(),
                adminSourceChangeService.isNvdTrackingFailing(),
                reviewQueueOverview.pendingCount(), reviewQueueOverview.recommendedCount());
    }
}
