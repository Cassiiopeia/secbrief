package kr.suhsaechan.secbrief.application.admin.notification;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountRow;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountService;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageKind;
import kr.suhsaechan.secbrief.application.notification.feedback.NotificationFeedbackCountRow;
import kr.suhsaechan.secbrief.application.notification.feedback.NotificationFeedbackRepository;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

/**
 * 관리자 알림 기록 (#129): 탭별 기록 쪽, 기록 상세(받은 기기 수 #148·피드백 #165), 최근 7일 기록·누름·피드백 수, 기기·대기 숫자, 일별 발송 결과·누름 수
 */
@Service
@RequiredArgsConstructor
public class AdminNotificationService {

    // 한 쪽 행 수
    public static final int PAGE_SIZE = 30;
    // 최근 기록 수 기간 (알림 기록 보관 30일 안)
    private static final Duration RECENT_RECORD_DURATION = Duration.ofDays(7);

    private final AdminNotificationQueryRepository adminNotificationQueryRepository;
    private final AdminUsageCountService adminUsageCountService;
    private final NotificationFeedbackRepository notificationFeedbackRepository;
    private final Clock clock;

    /**
     * page: 1부터 (1 미만은 1)
     */
    public Page<AdminNotificationRow> findPage(AdminNotificationScope scope, int page) {
        PageRequest pageRequest = PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE);
        return new PageImpl<>(adminNotificationQueryRepository.findRows(scope, PAGE_SIZE, pageRequest.getOffset()),
                pageRequest, adminNotificationQueryRepository.countRows(scope));
    }

    /**
     * 기록 상세 (없거나 공지면 RESOURCE_NOT_FOUND)
     */
    public AdminNotificationDetail findDetail(long notificationId) {
        AdminNotificationRow row = adminNotificationQueryRepository.findRow(notificationId)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
        return new AdminNotificationDetail(row, adminNotificationQueryRepository.findArticles(notificationId),
                notificationFeedbackRepository.countByNotification(notificationId));
    }

    public AdminNotificationRecordStats countRecentRecords() {
        return adminNotificationQueryRepository.countRecords(clock.instant().minus(RECENT_RECORD_DURATION));
    }

    /** 최근 7일 피드백 종류·사유별 건수 (#165) */
    public List<NotificationFeedbackCountRow> countRecentFeedbacks() {
        return notificationFeedbackRepository.countSince(clock.instant().minus(RECENT_RECORD_DURATION));
    }

    public AdminNotificationDeviceStats countDevices() {
        return adminNotificationQueryRepository.countDevices();
    }

    /**
     * 일별 표: 알림 누름 + 푸시 발송 결과 5종
     */
    public List<AdminUsageCountRow> summarizeDeliveryCounts() {
        return adminUsageCountService.summarize(Stream.concat(
                ApiUsageGroup.groupsOf(ApiUsageKind.NOTIFICATION_OPEN).stream(),
                ApiUsageGroup.groupsOf(ApiUsageKind.PUSH_DELIVERY).stream()).toList());
    }
}
