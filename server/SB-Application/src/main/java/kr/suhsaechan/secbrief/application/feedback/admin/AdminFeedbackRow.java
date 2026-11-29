package kr.suhsaechan.secbrief.application.feedback.admin;

import java.time.Instant;
import kr.suhsaechan.secbrief.common.text.TextTruncation;
import kr.suhsaechan.secbrief.member.feedback.FeedbackReport;
import kr.suhsaechan.secbrief.member.feedback.FeedbackStatus;

/**
 * 관리자 제보 표 1행: 번호, 종류 이름, 상태, 글 앞부분, 앱·기기, 에러 코드, 사진 수, 진단 여부, 받은 시각
 */
public record AdminFeedbackRow(long id, String categoryName, FeedbackStatus status, String messagePreview,
                               String platform, String appVersion, String osVersion, String deviceModel,
                               String errorCode, int imageCount, boolean hasDiagnostics, Instant createdAt) {

    // 표에 보일 글 앞부분 길이
    private static final int MESSAGE_PREVIEW_LENGTH = 120;

    public static AdminFeedbackRow from(FeedbackReport report, String categoryName) {
        return new AdminFeedbackRow(report.getId(), categoryName, report.getStatus(),
                TextTruncation.truncateKeepingSurrogatePairs(report.getMessage(), MESSAGE_PREVIEW_LENGTH),
                report.getPlatform(), report.getAppVersion(), report.getOsVersion(), report.getDeviceModel(),
                report.getErrorCode(), report.getImages().size(), report.hasDiagnostics(), report.getCreatedAt());
    }
}
