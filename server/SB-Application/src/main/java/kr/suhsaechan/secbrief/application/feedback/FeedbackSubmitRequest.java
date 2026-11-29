package kr.suhsaechan.secbrief.application.feedback;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * 앱이 보낸 제보 본문 (multipart report 칸의 JSON): 검증 전 값
 * 진단(diagnostics)은 앱이 "진단 정보 함께 보내기"를 끄면 없음
 */
public record FeedbackSubmitRequest(String categoryCode, String message, String replyEmail, String installationId,
                                    AppSummary app, DeviceSummary device, String errorCode, String screenPath,
                                    JsonNode diagnostics) {

    /**
     * 분류용 앱 값 (진단을 꺼도 보냄): 버전, 빌드 번호
     */
    public record AppSummary(String version, String buildNumber) {
    }

    /**
     * 분류용 기기 값 (진단을 꺼도 보냄): 플랫폼(IOS, ANDROID, WEB), OS 버전, 모델(진단을 끄면 없음)
     */
    public record DeviceSummary(String platform, String osVersion, String model) {
    }
}
