package kr.suhsaechan.secbrief.application.feedback;

/**
 * 제보 접수 결과: 제보 번호(문의할 때 쓰는 번호), 저장한 사진 수
 */
public record FeedbackSubmitResponse(long feedbackId, int storedImageCount) {
}
