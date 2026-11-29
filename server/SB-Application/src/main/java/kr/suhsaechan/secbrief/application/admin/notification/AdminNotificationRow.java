package kr.suhsaechan.secbrief.application.admin.notification;

import java.time.Instant;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;

/**
 * 알림 기록 1행: 번호, 대표 알림 종류(아침 요약은 null), 제목, 본문, 묶인 기사 수, 지금 보류 중인 기기 수, 누름 수, 기록·발송 시각
 * 기기 전용 기록(기기 전용 알림·아침 요약)은 받는 기기가 1대
 */
public record AdminNotificationRow(long id, AlertCategory alertCategory, String title, String body, long articleCount,
                                   long heldDeviceCount, long openCount, boolean isDeviceSpecific, Instant createdAt,
                                   Instant pushedAt) {
}
