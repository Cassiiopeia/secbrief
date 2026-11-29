package kr.suhsaechan.secbrief.application.feedback;

/**
 * 올라온 사진 1장 (검증 전): 보낸 쪽이 적은 형식, 원본 바이트
 */
public record FeedbackImageUpload(String contentType, byte[] originalBytes) {
}
