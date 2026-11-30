package kr.suhsaechan.secbrief.application.admin.notification;

import java.time.Instant;
import java.util.Locale;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;

/**
 * 알림 기록 1행: 번호, 대표 알림 종류(아침 요약은 null), 제목, 본문, 묶인 기사 수, 지금 보류 중인 기기 수, 누름 수, 받은 기기 수(#148), 기록·발송 시각
 * 기기 전용 기록(기기 전용 알림·아침 요약)은 받는 기기가 1대
 */
public record AdminNotificationRow(long id, AlertCategory alertCategory, String title, String body, long articleCount,
                                   long heldDeviceCount, long openCount, AdminNotificationDeliveryCounts deliveryCounts,
                                   boolean isDeviceSpecific, Instant createdAt, Instant pushedAt) {

    // 누름률을 낼 수 없을 때 (#148 이전 기록·아직 보류 중)
    private static final String NO_RATE_LABEL = "-";
    private static final double PERCENT = 100.0;

    /** 누름률 글자: 누름 ÷ 받은(접수) 기기, 소수 1자리 % (받은 기기 기록이 없으면 "-") */
    public String toOpenRateLabel() {
        if (deliveryCounts.acceptedCount() == 0) {
            return NO_RATE_LABEL;
        }
        return String.format(Locale.ROOT, "%.1f%%", openCount * PERCENT / deliveryCounts.acceptedCount());
    }
}
