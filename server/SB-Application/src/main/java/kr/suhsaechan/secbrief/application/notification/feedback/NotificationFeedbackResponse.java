package kr.suhsaechan.secbrief.application.notification.feedback;

import java.util.List;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.InterestKind;

/**
 * 알림 피드백 응답 (#165): 저장한 종류·사유 + 이 알림을 보내게 한 관심 기술(기기 기준, 끌 수 있게) + 관심 기술 밖 알림 종류
 * interestLinks 가 비고 alertCategories 가 있으면 관심 기술이 아니라 그 종류 알림(악용 중 등)으로 온 것
 */
public record NotificationFeedbackResponse(NotificationFeedbackKind kind, String reasonCode,
                                           List<InterestLinkResponse> interestLinks, List<AlertCategory> alertCategories) {

    /** 관심 기술 1개: 종류, code, 이름 (카탈로그 이름, 없으면 code), 이 기기가 지금 받는 중인지 (앱 알약 상태의 근거) */
    public record InterestLinkResponse(InterestKind kind, String code, String name, boolean isSubscribed) {
    }
}
