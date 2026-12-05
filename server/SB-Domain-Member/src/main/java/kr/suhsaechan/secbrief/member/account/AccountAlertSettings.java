package kr.suhsaechan.secbrief.member.account;

import java.time.LocalTime;
import kr.suhsaechan.secbrief.member.constant.AlertDeliveryMode;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;

/**
 * 계정이 연결된 기기의 알림 판정 값: 관심 기술, 받는 방식, 아침 요약 시각 (기기 값 대신 읽음)
 * 켠 알림 종류·방해 금지 시간·논문 묶음은 늘 기기 값
 */
public record AccountAlertSettings(AlertInterests interests, AlertDeliveryMode deliveryMode, LocalTime digestTime) {
}
