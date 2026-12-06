package kr.suhsaechan.secbrief.application.notification.feedback;

import java.util.List;
import kr.suhsaechan.secbrief.application.notification.feedback.NotificationFeedbackResponse.InterestLinkResponse;

/**
 * 이 알림을 보내게 한 관심 기술 (#308, 이 기기 기준): 관심 기술로 온 알림이 아니거나 모르는 기기면 빈 목록
 */
public record NotificationInterestLinkListResponse(List<InterestLinkResponse> interestLinks) {
}
