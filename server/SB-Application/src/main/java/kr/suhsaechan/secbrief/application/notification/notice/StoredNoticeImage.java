package kr.suhsaechan.secbrief.application.notification.notice;

/**
 * 저장소에 올린 공지 이미지: 객체 키, 줄인 가로·세로 (픽셀)
 */
public record StoredNoticeImage(String objectKey, int width, int height) {
}
