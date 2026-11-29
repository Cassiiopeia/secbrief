package kr.suhsaechan.secbrief.member.feedback;

/**
 * 저장할 제보 값 (검증·정리를 마친 것): 사진은 저장 뒤 attachImages 로 붙임
 */
public record FeedbackReportDraft(String categoryCode, String message, String replyEmail, String installationIdHash,
                                  String platform, String appVersion, String buildNumber, String osVersion,
                                  String deviceModel, String errorCode, String screenPath, String diagnosticsJson,
                                  int droppedImageCount) {
}
