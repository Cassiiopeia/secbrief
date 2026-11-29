package kr.suhsaechan.secbrief.application.admin.alertlevel;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

/**
 * 해외 지표 상태: 마지막 실패가 마지막 읽기보다 늦으면 실패 중, 읽은 적·실패한 적 없으면 확인 전, 그 밖 정상
 */
class AdminIndicatorStatusTest {

    private static final Instant CHECKED_AT = Instant.parse("2026-11-29T01:00:00Z");

    @Test
    void failingWhenLatestFailureIsAfterLatestReading() {
        assertThat(AdminIndicatorStatus.of(CHECKED_AT, CHECKED_AT.plusSeconds(3600))).isEqualTo(AdminIndicatorStatus.FAILING);
        assertThat(AdminIndicatorStatus.of(null, CHECKED_AT)).isEqualTo(AdminIndicatorStatus.FAILING);
    }

    @Test
    void healthyWhenReadAfterFailure() {
        assertThat(AdminIndicatorStatus.of(CHECKED_AT, CHECKED_AT.minusSeconds(3600))).isEqualTo(AdminIndicatorStatus.HEALTHY);
        assertThat(AdminIndicatorStatus.of(CHECKED_AT, null)).isEqualTo(AdminIndicatorStatus.HEALTHY);
    }

    @Test
    void notCheckedWhenNeverReadNorFailed() {
        assertThat(AdminIndicatorStatus.of(null, null)).isEqualTo(AdminIndicatorStatus.NOT_CHECKED);
    }
}
