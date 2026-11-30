package kr.suhsaechan.secbrief.application.notification;

import kr.suhsaechan.secbrief.member.constant.InterestKind;

/**
 * 기사를 알림으로 보내게 한 관심 기술 1개: 종류 + code (AlertRoutingPolicy.findMatchedInterests)
 */
public record AlertInterestLink(InterestKind kind, String code) {
}
