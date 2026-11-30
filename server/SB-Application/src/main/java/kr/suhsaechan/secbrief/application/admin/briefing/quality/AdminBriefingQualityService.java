package kr.suhsaechan.secbrief.application.admin.briefing.quality;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetchMethod;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.summary.quality.BriefQualityBatchService;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 브리핑 품질 관리 (#164): 화면 값 조립(숫자·출처별 주별 의심률·사유별 수·일괄 점검 상태), 일괄 점검 시작, 기사 1건 점검 결과
 */
@Service
@RequiredArgsConstructor
public class AdminBriefingQualityService {

    private static final Duration WEEK = Duration.ofDays(7);
    // 주 이름표: 주 시작 날짜 (예: 11/24 주)
    private static final DateTimeFormatter WEEK_LABEL_FORMAT = DateTimeFormatter.ofPattern("M/d").withZone(SeoulCalendar.SEOUL);

    private final AdminBriefingQualityQueryRepository adminBriefingQualityQueryRepository;
    private final BriefQualityBatchService briefQualityBatchService;
    private final SystemConfigService systemConfigService;
    private final SourceRepository sourceRepository;
    private final Clock clock;

    public AdminBriefingQualityOverview loadOverview() {
        Instant now = clock.instant();
        List<Instant> weekStarts = toWeekStarts(now);
        return new AdminBriefingQualityOverview(adminBriefingQualityQueryRepository.loadCounts(),
                adminBriefingQualityQueryRepository.loadSourceRows(weekStarts, now),
                adminBriefingQualityQueryRepository.loadKindRows(weekStarts.get(0)),
                weekStarts.stream().map(weekStart -> WEEK_LABEL_FORMAT.format(weekStart) + " 주").toList(),
                systemConfigService.getInt(ConfigKey.BRIEF_QUALITY_DAILY_CHECK_LIMIT),
                briefQualityBatchService.countRemainingToday(), briefQualityBatchService.isRunning(),
                briefQualityBatchService.findLastProgress().orElse(null),
                loadFactsOnlySources());
    }

    /** 켜진 출처 > 다시 받기 방식별 이름 (다시 받지 않음, 게시자 요약만): 안내 문구가 출처 시드를 따라가게 함 */
    AdminBriefingQualityFactsOnlySources loadFactsOnlySources() {
        List<Source> enabledSources = sourceRepository.findAllByIsEnabledTrueOrderByIdAsc();
        return new AdminBriefingQualityFactsOnlySources(
                toSourceNames(enabledSources, SourceTextRefetchMethod.NOT_SUPPORTED),
                toSourceNames(enabledSources, SourceTextRefetchMethod.ARTICLE_PAGE_DESCRIPTION));
    }

    private static List<String> toSourceNames(List<Source> sources, SourceTextRefetchMethod refetchMethod) {
        return sources.stream()
                .filter(source -> SourceTextRefetchMethod.of(source.getCode()) == refetchMethod)
                .map(Source::getDisplayName)
                .toList();
    }

    /** 일괄 점검 시작 (돌고 있거나 남은 수·대상이 없으면 0), 반환은 이번 회차 대상 수 */
    public int startBatch() {
        return briefQualityBatchService.startIfIdle();
    }

    public boolean isBatchRunning() {
        return briefQualityBatchService.isRunning();
    }

    /** 기사 1건의 지금 브리핑 점검 결과 (점검 전이면 null) */
    public AdminBriefingQuality findQuality(long articleId, boolean isCurrentBriefChecked) {
        if (!isCurrentBriefChecked) {
            return null;
        }
        return adminBriefingQualityQueryRepository.findLastCheck(articleId).orElse(null);
    }

    // 이번 주(서울 월요일 시작) 포함 WEEK_COUNT 주의 시작 시각 (오래된 주부터)
    private static List<Instant> toWeekStarts(Instant now) {
        Instant thisWeekStart = SeoulCalendar.startOfWeek(now);
        List<Instant> weekStarts = new ArrayList<>();
        for (int weeksAgo = AdminBriefingQualityQueryRepository.WEEK_COUNT - 1; weeksAgo >= 0; weeksAgo--) {
            weekStarts.add(thisWeekStart.minus(WEEK.multipliedBy(weeksAgo)));
        }
        return weekStarts;
    }
}
