package kr.suhsaechan.secbrief.member.feedback;

/**
 * 저장소에 올린 사진 1장: 객체 키, JPEG 바이트 수, 가로·세로 (픽셀)
 */
public record StoredFeedbackImage(String objectKey, int byteSize, int width, int height) {
}
