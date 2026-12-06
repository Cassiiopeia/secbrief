package kr.suhsaechan.secbrief.web.controller;

import jakarta.validation.Valid;
import kr.suhsaechan.secbrief.application.notification.feedback.NotificationFeedbackReasonListResponse;
import kr.suhsaechan.secbrief.application.notification.feedback.NotificationFeedbackRequest;
import kr.suhsaechan.secbrief.application.notification.feedback.NotificationFeedbackResponse;
import kr.suhsaechan.secbrief.application.notification.feedback.NotificationFeedbackService;
import kr.suhsaechan.secbrief.application.notification.feedback.NotificationInterestLinkListResponse;
import kr.suhsaechan.secbrief.application.notification.feedback.NotificationInterestLinkRequest;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 알림 피드백 API (인증 없음, #165): 관련 없어요 사유 목록, 알림 1건에 도움됐어요·관련 없어요, 알림 1건을 보내게 한 관심 기술 조회(#308)
 * 응답에 이 알림을 보내게 한 관심 기술을 실어 앱이 바로 끌 수 있게 함 (끄기는 PUT /api/v1/push-devices/interest)
 */
@RestController
@RequiredArgsConstructor
public class NotificationFeedbackController {

    private final NotificationFeedbackService notificationFeedbackService;

    @GetMapping("/api/v1/notification-feedback/reasons")
    public ApiResponse<NotificationFeedbackReasonListResponse> findReasons() {
        return ApiResponse.of(notificationFeedbackService.findReasons());
    }

    @PostMapping("/api/v1/notifications/{notificationId:\\d+}/feedback")
    public ApiResponse<NotificationFeedbackResponse> submitFeedback(@PathVariable long notificationId,
                                                                    @Valid @RequestBody NotificationFeedbackRequest request) {
        return ApiResponse.of(notificationFeedbackService.submit(notificationId, request));
    }

    // 읽기 전용 (푸시 토큰이 주소에 남지 않게 POST)
    @PostMapping("/api/v1/notifications/{notificationId:\\d+}/interest-links")
    public ApiResponse<NotificationInterestLinkListResponse> findInterestLinks(
            @PathVariable long notificationId, @Valid @RequestBody NotificationInterestLinkRequest request) {
        return ApiResponse.of(notificationFeedbackService.findInterestLinks(notificationId, request));
    }
}
