package kr.suhsaechan.secbrief.application.account;

import java.time.LocalTime;
import kr.suhsaechan.secbrief.member.constant.AlertDeliveryMode;

/**
 * 관심 소식 받는 방식 + 아침 요약 시각 (계정·기기 공통 값)
 */
public record DeliverySettings(AlertDeliveryMode deliveryMode, LocalTime digestTime) {
}
