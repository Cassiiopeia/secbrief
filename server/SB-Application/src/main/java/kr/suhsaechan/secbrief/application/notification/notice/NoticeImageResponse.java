package kr.suhsaechan.secbrief.application.notification.notice;

import kr.suhsaechan.secbrief.member.entity.NoticeDisplay;

/**
 * 공지 이미지 응답: 경로(/api/v1/notices/{번호}/image?v=…), 가로·세로 (픽셀, 비율 자리 잡기용), 화면 읽기 설명 (없으면 null)
 */
public record NoticeImageResponse(String path, int width, int height, String altText) {

    public static NoticeImageResponse from(NoticeDisplay noticeDisplay) {
        if (noticeDisplay == null || !noticeDisplay.hasImage()) {
            return null;
        }
        return new NoticeImageResponse(
                NoticeImagePaths.toImagePath(noticeDisplay.getNotificationId(), noticeDisplay.getImageObjectKey()),
                noticeDisplay.getImageWidth(), noticeDisplay.getImageHeight(), noticeDisplay.getImageAltText());
    }
}
