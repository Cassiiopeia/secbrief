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
}
