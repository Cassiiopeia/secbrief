package kr.suhsaechan.secbrief.web.scheduler;

import kr.suhsaechan.secbrief.application.sourcechange.EpssRefreshService;
import kr.suhsaechan.secbrief.application.sourcechange.NvdChangeTrackService;
import kr.suhsaechan.secbrief.application.sourcechange.NvdVersionRangeBackfillService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 원문 변경 추적 틱 2개 (#153, 토큰 0): NVD 수정분 대조 (2시간), EPSS 받기 (1시간마다 확인, 12시간에 1번)
 * secbrief.source-change.enabled=false 면 빈을 만들지 않음 (테스트는 서비스를 직접 부름)
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "secbrief.source-change.enabled", havingValue = "true", matchIfMissing = true)
public class SourceChangeScheduler {

    private final NvdChangeTrackService nvdChangeTrackService;
    private final EpssRefreshService epssRefreshService;
    private final NvdVersionRangeBackfillService nvdVersionRangeBackfillService;

    @Scheduled(fixedDelayString = "${secbrief.source-change.tick-milliseconds}",
            initialDelayString = "${secbrief.source-change.initial-delay-milliseconds}")
    public void trackNvdChanges() {
        try {
            // 영향 버전 범위 채우기는 성공 1번까지만 (같은 틱에서 NVD 요청을 차례로)
            nvdVersionRangeBackfillService.backfillOnce();
            nvdChangeTrackService.trackChanges();
        } catch (RuntimeException exception) {
            // 기록 단계 자체가 실패한 경우 (DB 오류 등): 다음 틱에 다시
            log.error("[source change] failed 500 : nvd tick, code={}", exception.getClass().getSimpleName());
        }
    }

    @Scheduled(fixedDelayString = "${secbrief.source-change.epss-tick-milliseconds}",
            initialDelayString = "${secbrief.source-change.epss-initial-delay-milliseconds}")
    public void refreshEpssScores() {
        try {
            epssRefreshService.refreshScores();
        } catch (RuntimeException exception) {
            log.error("[source change] failed 500 : epss tick, code={}", exception.getClass().getSimpleName());
        }
    }
}
