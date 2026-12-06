package kr.suhsaechan.secbrief.application.health.source;

import static kr.suhsaechan.secbrief.application.health.source.SourceHealthFixtures.NOW;
import static kr.suhsaechan.secbrief.application.health.source.SourceHealthFixtures.apiFailure;
import static kr.suhsaechan.secbrief.application.health.source.SourceHealthFixtures.formatFailure;
import static kr.suhsaechan.secbrief.application.health.source.SourceHealthFixtures.interrupted;
import static kr.suhsaechan.secbrief.application.health.source.SourceHealthFixtures.notModified;
import static kr.suhsaechan.secbrief.application.health.source.SourceHealthFixtures.snapshot;
import static kr.suhsaechan.secbrief.application.health.source.SourceHealthFixtures.success;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import org.junit.jupiter.api.Test;

/**
 * 출처 감시 4종 판정: 운영 실측 모양(빈번·드문 출처, 1회짜리 실패, 배포 중단)으로 오탐이 없고 실제 이상은 잡는지
 */
class SourceHealthMonitorJudgementTest {

    private static final Duration MINIMUM_QUIET = Duration.ofHours(6);
    private static final Duration MAXIMUM_QUIET = Duration.ofHours(720);
    private static final SourceRunStatistics QUIET_STATISTICS = new SourceRunStatistics(48, 0, 600, 5, 300, 0, 0);

    // 출처 멈춤

    @Test
    void frequentSourceSilentForEighteenHoursIsNoticeOnlyStall() {
        // NVD 모양: 하루 40건 이상
        SourceHealthSnapshot snapshot = snapshot(SourceHealthFixtures.uniformBaseline(48), NOW.minus(Duration.ofHours(18)),
                List.of(success(10, 0, 0, 0)), QUIET_STATISTICS);

        HealthCheckResult judgement = SourceStalledMonitor.judgeStall(snapshot, 5, MINIMUM_QUIET, MAXIMUM_QUIET, NOW);

        // 수집이 정상이면 심각·알림 없이 참고(조용함)로만 보임 (#316)
        assertThat(judgement.isAbnormal()).isTrue();
        assertThat(judgement.severity()).isEqualTo(HealthSeverity.NOTICE);
        assertThat(judgement.isOperatorAlertTarget()).isFalse();
        assertThat(judgement.summary()).contains("18시간째 새 글이 없어요");
    }

    @Test
    void weekdayWithFewerThanThreeSamplesPausesStallJudgement() {
        // 첫 게시 10일 전: 학습은 끝났지만 요일마다 기록 1~2번뿐 (토·일에 걸친 18시간 조용함)
        List<PublishedHourCount> hourCounts = new java.util.ArrayList<>();
        for (int day = 1; day <= 7; day++) {
            for (int hour = 0; hour < 24; hour++) {
                hourCounts.add(new PublishedHourCount(day, hour, 10));
            }
        }
        SourceCollectBaseline shortBaseline = SourceCollectBaseline.calculate(hourCounts, NOW.minus(Duration.ofDays(10)), NOW);
        SourceHealthSnapshot snapshot = snapshot(shortBaseline, NOW.minus(Duration.ofHours(18)),
                List.of(success(10, 0, 0, 0)), QUIET_STATISTICS);

        HealthCheckResult judgement = SourceStalledMonitor.judgeStall(snapshot, 5, MINIMUM_QUIET, MAXIMUM_QUIET, NOW);

        assertThat(shortBaseline.isLearning()).isFalse();
        assertThat(shortBaseline.hasEnoughDaySamples(NOW.minus(Duration.ofHours(18)), NOW)).isFalse();
        assertThat(judgement.isAbnormal()).isFalse();
        assertThat(judgement.summary()).contains("판정을 쉬어요");
    }

    @Test
    void shortQuietPeriodIsNotStallEvenForFrequentSource() {
        SourceHealthSnapshot snapshot = snapshot(SourceHealthFixtures.uniformBaseline(48), NOW.minus(Duration.ofHours(4)),
                List.of(success(10, 0, 0, 0)), QUIET_STATISTICS);

        assertThat(SourceStalledMonitor.judgeStall(snapshot, 5, MINIMUM_QUIET, MAXIMUM_QUIET, NOW).isAbnormal()).isFalse();
    }

    @Test
    void rareSourceQuietForDaysIsNotStallUntilMaximumWait() {
        // 운영 실측: CISA KEV 새 글 간격 최대 48시간, NODEJS 한 달 1건 > 하루 1건 출처가 2일 조용해도 기대 2건 < 5건
        SourceHealthSnapshot dailySource = snapshot(SourceHealthFixtures.uniformBaseline(1), NOW.minus(Duration.ofHours(48)),
                List.of(success(10, 0, 0, 0)), QUIET_STATISTICS);
        assertThat(SourceStalledMonitor.judgeStall(dailySource, 5, MINIMUM_QUIET, MAXIMUM_QUIET, NOW).isAbnormal()).isFalse();

        SourceHealthSnapshot monthQuiet = snapshot(SourceHealthFixtures.uniformBaseline(0), NOW.minus(Duration.ofDays(31)),
                List.of(success(10, 0, 0, 0)), QUIET_STATISTICS);
        HealthCheckResult judgement = SourceStalledMonitor.judgeStall(monthQuiet, 5, MINIMUM_QUIET, MAXIMUM_QUIET, NOW);
        assertThat(judgement.isAbnormal()).isTrue();
        assertThat(judgement.severity()).isEqualTo(HealthSeverity.WARNING);
        assertThat(SourceStalledMonitor.judgeStall(monthQuiet, 5, MINIMUM_QUIET, Duration.ZERO, NOW).isAbnormal()).isFalse();
    }

    @Test
    void learningSourceOnlyUsesMaximumWait() {
        SourceHealthSnapshot snapshot = snapshot(SourceHealthFixtures.learningBaseline(), NOW.minus(Duration.ofHours(30)),
                List.of(success(10, 0, 0, 0)), QUIET_STATISTICS);

        assertThat(SourceStalledMonitor.judgeStall(snapshot, 5, MINIMUM_QUIET, MAXIMUM_QUIET, NOW).isAbnormal()).isFalse();
    }

    // 수집 실패 반복

    @Test
    void singleFailuresAndDeployInterruptionsAreNotRepeatedFailure() {
        // 운영 실측: 시간 초과 4회·배포 중단 1회, 모두 1회짜리
        SourceHealthSnapshot snapshot = snapshot(SourceHealthFixtures.uniformBaseline(48), NOW,
                List.of(interrupted(10), apiFailure(40, null), success(70, 1, 1, 0)), QUIET_STATISTICS);

        assertThat(SourceCollectFailingMonitor.judgeFailures(snapshot, 3).isAbnormal()).isFalse();
    }

    @Test
    void consecutiveFailuresAreDetectedWithLastStatusCode() {
        SourceHealthSnapshot snapshot = snapshot(SourceHealthFixtures.uniformBaseline(48), NOW,
                List.of(apiFailure(10, 403), interrupted(25), apiFailure(40, 403), apiFailure(70, null), success(100, 1, 1, 0)),
                QUIET_STATISTICS);

        HealthCheckResult judgement = SourceCollectFailingMonitor.judgeFailures(snapshot, 3);

        assertThat(judgement.isAbnormal()).isTrue();
        assertThat(judgement.severity()).isEqualTo(HealthSeverity.WARNING);
        assertThat(judgement.summary()).contains("3회 연속").contains("응답 403");
        assertThat(judgement.isOperatorAlertTarget()).isTrue();
    }

    @Test
    void scatteredFailuresAboveBaselineRateAreDetected() {
        // 24시간 10회 중 6회 실패, 14일 기준 실패율 1%
        SourceRunStatistics statistics = new SourceRunStatistics(10, 6, 300, 3, 200, 0, 0);
        SourceHealthSnapshot snapshot = snapshot(SourceHealthFixtures.uniformBaseline(48), NOW,
                List.of(success(10, 1, 1, 0), apiFailure(40, 503)), statistics);

        HealthCheckResult judgement = SourceCollectFailingMonitor.judgeFailures(snapshot, 3);

        // 드문드문 실패는 통계 판정이라 화면 표시만
        assertThat(judgement.isAbnormal()).isTrue();
        assertThat(judgement.isOperatorAlertTarget()).isFalse();
    }

    @Test
    void consecutiveFormatErrorsCountAsCollectFailureAndAlert() {
        SourceHealthSnapshot snapshot = snapshot(SourceHealthFixtures.uniformBaseline(48), NOW,
                List.of(formatFailure(10), interrupted(20), apiFailure(40, 500), formatFailure(70), success(100, 1, 1, 0)),
                QUIET_STATISTICS);

        HealthCheckResult judgement = SourceCollectFailingMonitor.judgeFailures(snapshot, 3);

        assertThat(judgement.isAbnormal()).isTrue();
        assertThat(judgement.isOperatorAlertTarget()).isTrue();
        assertThat(judgement.summary()).contains("3회 연속").contains("형식 읽기 실패");
    }

    // 형식 변경 의심

    @Test
    void twoConsecutiveFormatErrorsAreCritical() {
        SourceHealthSnapshot snapshot = snapshot(SourceHealthFixtures.uniformBaseline(48), NOW,
                List.of(formatFailure(10), interrupted(20), formatFailure(40), success(70, 1, 5, 0)), QUIET_STATISTICS);

        HealthCheckResult judgement = SourceFormatChangedMonitor.judgeFormat(snapshot, 0.5);

        assertThat(judgement.isAbnormal()).isTrue();
        assertThat(judgement.severity()).isEqualTo(HealthSeverity.CRITICAL);
    }

    @Test
    void highRejectRatioOverRecentFetchesIsDetectedAndNotModifiedIsSkipped() {
        SourceHealthSnapshot snapshot = snapshot(SourceHealthFixtures.uniformBaseline(48), NOW,
                List.of(notModified(5), success(10, 0, 10, 8), success(40, 0, 10, 6), notModified(60), success(70, 1, 10, 4)),
                QUIET_STATISTICS);

        assertThat(SourceFormatChangedMonitor.judgeFormat(snapshot, 0.5).isAbnormal()).isTrue();
        assertThat(SourceFormatChangedMonitor.judgeFormat(snapshot, 0.7).isAbnormal()).isFalse();
    }

    @Test
    void emptyFetchesAreUnusualOnlyWhenSourceNeverReturnedEmpty() {
        List<SourceCollectRunSample> emptyRuns = List.of(success(10, 0, 0, 0), success(40, 0, 0, 0), success(70, 0, 0, 0));
        // 14일 300회 중 0개는 이번 3회뿐
        SourceHealthSnapshot usuallyFull = snapshot(SourceHealthFixtures.uniformBaseline(48), NOW, emptyRuns,
                new SourceRunStatistics(48, 0, 300, 0, 300, 3, 0));
        // NVD 처럼 원래 0개가 흔함
        SourceHealthSnapshot oftenEmpty = snapshot(SourceHealthFixtures.uniformBaseline(48), NOW, emptyRuns,
                new SourceRunStatistics(48, 0, 300, 0, 300, 120, 0));

        assertThat(SourceFormatChangedMonitor.judgeFormat(usuallyFull, 0.5).isAbnormal()).isTrue();
        assertThat(SourceFormatChangedMonitor.judgeFormat(oftenEmpty, 0.5).isAbnormal()).isFalse();
    }

    @Test
    void recordsWithoutItemCountsAreNotJudged() {
        // V0.18.3 이전 기록: 항목 수 null
        SourceHealthSnapshot snapshot = snapshot(SourceHealthFixtures.uniformBaseline(48), NOW,
                List.of(success(10, 1, null, null), success(40, 1, null, null), success(70, 1, null, null)), QUIET_STATISTICS);

        assertThat(SourceFormatChangedMonitor.judgeFormat(snapshot, 0.5).isAbnormal()).isFalse();
    }

    // 새 글 폭증·중복 의심

    @Test
    void surgeAboveMultipleOfExpectationIsDetected() {
        // 하루 24건 출처: 6시간 기대 6건, 새 글 40건
        SourceHealthSnapshot snapshot = snapshot(SourceHealthFixtures.uniformBaseline(24), NOW, List.of(),
                new SourceRunStatistics(12, 0, 300, 0, 300, 0, 40));

        assertThat(SourceSurgeMonitor.judgeSurge(snapshot, 5, 30, NOW).isAbnormal()).isTrue();
        assertThat(SourceSurgeMonitor.judgeSurge(snapshot, 5, 50, NOW).isAbnormal()).isFalse();
    }

    @Test
    void frequentSourceNormalVolumeAndLearningSourceAreNotSurge() {
        // 하루 200건 출처의 6시간 40건은 평소
        SourceHealthSnapshot busy = snapshot(SourceHealthFixtures.uniformBaseline(200), NOW, List.of(),
                new SourceRunStatistics(12, 0, 300, 0, 300, 0, 40));
        SourceHealthSnapshot learning = snapshot(SourceHealthFixtures.learningBaseline(), NOW, List.of(),
                new SourceRunStatistics(12, 0, 300, 0, 300, 0, 400));

        assertThat(SourceSurgeMonitor.judgeSurge(busy, 5, 30, NOW).isAbnormal()).isFalse();
        assertThat(SourceSurgeMonitor.judgeSurge(learning, 5, 30, NOW).isAbnormal()).isFalse();
    }

    @Test
    void repeatedTitlesSuggestBrokenDuplicateCheck() {
        SourceHealthSnapshot duplicated = snapshot(SourceHealthFixtures.uniformBaseline(24), NOW, List.of(),
                QUIET_STATISTICS, 12, 9);
        SourceHealthSnapshot fewRepeats = snapshot(SourceHealthFixtures.uniformBaseline(24), NOW, List.of(),
                QUIET_STATISTICS, 20, 4);

        assertThat(SourceSurgeMonitor.judgeSurge(duplicated, 5, 30, NOW).isAbnormal()).isTrue();
        assertThat(SourceSurgeMonitor.judgeSurge(fewRepeats, 5, 30, NOW).isAbnormal()).isFalse();
    }
}
