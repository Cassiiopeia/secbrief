package kr.suhsaechan.secbrief.web.admin.support;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.application.notification.notice.AdminNoticeService;
import kr.suhsaechan.secbrief.member.constant.NoticeCallToActionKind;
import kr.suhsaechan.secbrief.member.constant.NoticeDisplayStatus;
import kr.suhsaechan.secbrief.member.constant.NoticeTargetPlatform;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 템플릿용 공지 이름·배지 색: ${@adminNoticeLabels.statusOf(상태)}, statusToneOf, filterOf(필터 값), platformOf, callToActionKindOf, periodOf
 * 필터 순서: 전체 > 노출 중 > 예약 > 끝남 > 알림함만
 */
@Component("adminNoticeLabels")
@RequiredArgsConstructor
public class AdminNoticeLabels {

    private final AdminDateTimeFormatter adminDateTimeFormatter;

    // 표 위 필터 칩 순서 (ALL + NoticeDisplayStatus 이름)
    public static final List<String> FILTER_STATUS_NAMES = List.of(AdminNoticeService.ALL_STATUS_NAME,
            NoticeDisplayStatus.SHOWING.name(), NoticeDisplayStatus.SCHEDULED.name(), NoticeDisplayStatus.ENDED.name(),
            NoticeDisplayStatus.INBOX_ONLY.name());

    public List<String> filterStatusNames() {
        return FILTER_STATUS_NAMES;
    }

    public String statusOf(NoticeDisplayStatus displayStatus) {
        return switch (displayStatus) {
            case INBOX_ONLY -> "알림함만";
            case SCHEDULED -> "예약";
            case SHOWING -> "노출 중";
            case ENDED -> "종료";
        };
    }

    /**
     * 배지 색: 노출 중 success, 예약 info, 종료·알림함만 ghost
     */
    public String statusToneOf(NoticeDisplayStatus displayStatus) {
        return switch (displayStatus) {
            case SHOWING -> "success";
            case SCHEDULED -> "info";
            case INBOX_ONLY, ENDED -> "ghost";
        };
    }

    public String filterOf(String statusName) {
        return AdminNoticeService.ALL_STATUS_NAME.equals(statusName)
                ? "전체"
                : statusOf(NoticeDisplayStatus.valueOf(statusName));
    }

    /**
     * 노출 기간 글자: 시작 없음 > 바로, 끝 없음 > 계속 (예: 바로 ~ 2026-12-08 09:00)
     */
    public String periodOf(Instant displayStartsAt, Instant displayEndsAt) {
        String startText = displayStartsAt == null ? "바로" : adminDateTimeFormatter.format(displayStartsAt);
        String endText = displayEndsAt == null ? "계속" : adminDateTimeFormatter.format(displayEndsAt);
        return startText + " ~ " + endText;
    }

    public List<NoticeTargetPlatform> platforms() {
        return List.of(NoticeTargetPlatform.values());
    }

    public String platformOf(NoticeTargetPlatform targetPlatform) {
        return switch (targetPlatform) {
            case ALL -> "전체";
            case IOS -> "iOS";
            case ANDROID -> "Android";
        };
    }

    public List<NoticeCallToActionKind> callToActionKinds() {
        return List.of(NoticeCallToActionKind.values());
    }

    public String callToActionKindOf(NoticeCallToActionKind callToActionKind) {
        return callToActionKind == NoticeCallToActionKind.APP_ROUTE ? "앱 화면" : "웹 주소";
    }
}
