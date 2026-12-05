package kr.suhsaechan.secbrief.application.account;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/**
 * 장기 미사용 (2년, 안내 30일 전) 경계 날짜: 삭제 기준 시각, 예정일, 안내 구간 시작·끝, 안내 1번
 */
class InactiveAccountPolicyTest {

    // 서울 2025-01-10 09:00
    private static final Instant LAST_SEEN_AT = Instant.parse("2025-01-10T00:00:00Z");

    @Test
    void deletionCutoffIsTwoYearsBeforeNow() {
        Instant now = Instant.parse("2027-01-10T00:00:00Z");

        assertThat(InactiveAccountPolicy.toDeletionCutoff(now)).isEqualTo(LAST_SEEN_AT);
        // 기준 시각과 같으면 아직 삭제 대상 아님 (lastSeenAt < cutoff 만)
        assertThat(LAST_SEEN_AT.isBefore(InactiveAccountPolicy.toDeletionCutoff(now))).isFalse();
        assertThat(LAST_SEEN_AT.isBefore(InactiveAccountPolicy.toDeletionCutoff(now.plusSeconds(1)))).isTrue();
    }

    @Test
    void deletionNoticeCutoffMatchesTheStartOfTheNoticeWindow() {
        // 정리 30일 전 시각
        Instant noticeStart = Instant.parse("2026-12-11T00:00:00Z");

        assertThat(InactiveAccountPolicy.toDeletionNoticeCutoff(noticeStart)).isEqualTo(LAST_SEEN_AT);
        assertThat(InactiveAccountPolicy.toDeletionNoticeCutoff(noticeStart.minusSeconds(1))).isBefore(LAST_SEEN_AT);
    }

    @Test
    void scheduledDeletionDateIsSeoulDatePlusTwoYears() {
        assertThat(InactiveAccountPolicy.toScheduledDeletionDate(LAST_SEEN_AT)).isEqualTo(LocalDate.of(2027, 1, 10));
        // UTC 저녁 = 서울 다음 날
        assertThat(InactiveAccountPolicy.toScheduledDeletionDate(Instant.parse("2025-01-10T16:00:00Z")))
                .isEqualTo(LocalDate.of(2027, 1, 11));
    }

    @Test
    void noticeStartsThirtyDaysBeforeDeletionOnlyOnce() {
        Instant noticeStart = Instant.parse("2026-12-11T00:00:00Z");

        assertThat(InactiveAccountPolicy.findDeletionNoticeDate(LAST_SEEN_AT, null, noticeStart.minusSeconds(1))).isEmpty();
        assertThat(InactiveAccountPolicy.findDeletionNoticeDate(LAST_SEEN_AT, null, noticeStart))
                .contains(LocalDate.of(2027, 1, 10));
        assertThat(InactiveAccountPolicy.findDeletionNoticeDate(LAST_SEEN_AT, noticeStart, noticeStart.plusSeconds(60)))
                .isEmpty();
    }
}
