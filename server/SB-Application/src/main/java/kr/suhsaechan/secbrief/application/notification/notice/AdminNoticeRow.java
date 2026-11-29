package kr.suhsaechan.secbrief.application.notification.notice;

import java.time.Instant;
import kr.suhsaechan.secbrief.member.constant.NoticeDisplayStatus;
import kr.suhsaechan.secbrief.member.constant.NoticeTargetPlatform;
import kr.suhsaechan.secbrief.member.entity.NoticeDisplay;
import kr.suhsaechan.secbrief.member.entity.Notification;

/**
 * 관리자 공지 표 1행: 글(번호·제목·본문·고정·시각·푸시), 버튼, 모달 설정·노출 상태, 이미지, 모달 집계 4개
 * 표시 설정 행이 없는 공지는 기본값(모달 꺼짐)으로 채움
 */
public record AdminNoticeRow(Long id, String title, String body, boolean isPinned, Instant createdAt, Instant updatedAt,
                             Instant pushedAt, NoticeCallToAction callToAction, boolean isModalEnabled,
                             Instant displayStartsAt, Instant displayEndsAt, int priority,
                             NoticeTargetPlatform targetPlatform, int contentVersion, String imagePath, Integer imageWidth,
                             Integer imageHeight, String imageAltText, NoticeDisplayStatus displayStatus,
                             long modalShownCount, long modalClosedCount, long modalSnoozedCount,
                             long modalCtaTappedCount) {

    public static AdminNoticeRow from(Notification notice, NoticeDisplay noticeDisplay, Instant now) {
        NoticeDisplay display = noticeDisplay == null ? NoticeDisplay.defaultsFor(notice.getId()) : noticeDisplay;
        return new AdminNoticeRow(notice.getId(), notice.getTitle(), notice.getBody(), notice.isPinned(),
                notice.getCreatedAt(), notice.getUpdatedAt(), notice.getPushedAt(),
                NoticeCallToAction.fromStored(display.getCtaLabel(), display.getCtaAppRoute(), notice.getLinkUrl()),
                display.isModalEnabled(), display.getDisplayStartsAt(), display.getDisplayEndsAt(), display.getPriority(),
                display.getTargetPlatform(), display.getContentVersion(),
                NoticeImagePaths.toImagePath(notice.getId(), display.getImageObjectKey()), display.getImageWidth(),
                display.getImageHeight(), display.getImageAltText(), display.toDisplayStatus(now),
                display.getModalShownCount(), display.getModalClosedCount(), display.getModalSnoozedCount(),
                display.getModalCtaTappedCount());
    }

    /**
     * 고치기 화면 입력 칸 값 (다시 보여 주기·이미지 빼기는 끔)
     */
    public NoticeForm toForm() {
        return new NoticeForm(title, body, isPinned,
                callToAction == null ? NoticeCallToAction.NONE_KIND_NAME : callToAction.kind().name(),
                callToAction == null || callToAction.label() == null ? "" : callToAction.label(),
                callToAction == null ? "" : callToAction.target(), isModalEnabled,
                NoticeModalSchedule.toDateTimeInputText(displayStartsAt),
                NoticeModalSchedule.toDateTimeInputText(displayEndsAt), String.valueOf(priority), targetPlatform.name(),
                imageAltText == null ? "" : imageAltText, false, false);
    }

    public boolean hasImage() {
        return imagePath != null;
    }

    /**
     * 모달 버튼 누름 비율 (보인 횟수 대비, 0~100 정수, 한 번도 안 보였으면 0)
     */
    public long ctaTapRatePercent() {
        return modalShownCount == 0 ? 0 : Math.round(modalCtaTappedCount * 100.0 / modalShownCount);
    }
}
