package kr.suhsaechan.secbrief.application.account;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;

/**
 * 장기 미사용 계정 (설계 §0-10): 마지막 접속 2년 지나면 삭제, 삭제 30일 전부터 연결 기기에 푸시(#299), 그 구간에 앱을 열면 안내 1번
 * 날짜 계산은 서울 시각 기준
 */
public final class InactiveAccountPolicy {

    static final int INACTIVE_YEARS = 2;
    static final int DELETION_NOTICE_DAYS = 30;

    private InactiveAccountPolicy() {
    }

    /** 이 시각보다 마지막 접속이 이르면 삭제 대상 (지금 - 2년) */
    public static Instant toDeletionCutoff(Instant now) {
        return ZonedDateTime.ofInstant(now, SeoulCalendar.SEOUL).minusYears(INACTIVE_YEARS).toInstant();
    }

    /** 마지막 접속이 이 시각 이하면 삭제 30일 전 구간 (지금 + 30일 - 2년) */
    public static Instant toDeletionNoticeCutoff(Instant now) {
        return toDeletionCutoff(now.plus(Duration.ofDays(DELETION_NOTICE_DAYS)));
    }

    /** 마지막 접속 > 삭제 예정 날짜 (서울, 마지막 접속 + 2년) */
    public static LocalDate toScheduledDeletionDate(Instant lastSeenAt) {
        return ZonedDateTime.ofInstant(lastSeenAt, SeoulCalendar.SEOUL).plusYears(INACTIVE_YEARS).toLocalDate();
    }

    /**
     * 안내할 삭제 예정일: 삭제 30일 전 구간이고 아직 안내하지 않았으면 그 날짜, 아니면 빈 값
     */
    public static Optional<LocalDate> findDeletionNoticeDate(Instant lastSeenAt, Instant deletionNoticeShownAt, Instant now) {
        Instant deletionAt = ZonedDateTime.ofInstant(lastSeenAt, SeoulCalendar.SEOUL).plusYears(INACTIVE_YEARS).toInstant();
        boolean isInNoticeWindow = !now.isBefore(deletionAt.minus(Duration.ofDays(DELETION_NOTICE_DAYS)));
        return isInNoticeWindow && deletionNoticeShownAt == null
                ? Optional.of(toScheduledDeletionDate(lastSeenAt))
                : Optional.empty();
    }
}
