package kr.suhsaechan.secbrief.application.health.server;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummaryDailyUsage;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummaryUsageBoard;
import kr.suhsaechan.secbrief.application.ai.AiBudgetGuard;
import kr.suhsaechan.secbrief.application.health.HealthCheckContext;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.application.health.HealthMonitor;
import kr.suhsaechan.secbrief.application.paper.PaperSummaryProcessService;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * AI 예산·한도 도달 (AI_LIMIT_REACHED, #293)
 * 대상 4개: 하루 예산, 이번 달 예산, 기사 요약 하루 호출 상한, 논문 요약 하루 호출 상한
 */
@Component
@RequiredArgsConstructor
public class AiLimitReachedMonitor implements HealthMonitor {

    public static final String MONITOR_CODE = "AI_LIMIT_REACHED";
    static final String DAILY_BUDGET_TARGET_KEY = "AI_DAILY_BUDGET";
    static final String MONTHLY_BUDGET_TARGET_KEY = "AI_MONTHLY_BUDGET";
    static final String SUMMARY_LIMIT_TARGET_KEY = "SUMMARY_DAILY_LIMIT";
    static final String PAPER_LIMIT_TARGET_KEY = "PAPER_SUMMARY_DAILY_LIMIT";

    private final AiBudgetGuard aiBudgetGuard;
    private final PaperSummaryProcessService paperSummaryProcessService;
    private final ArticleSummaryUsageBoard articleSummaryUsageBoard;

    @Override
    public String monitorCode() {
        return MONITOR_CODE;
    }

    @Override
    public String monitorLabel() {
        return "AI 예산·한도 도달";
    }

    @Override
    public ConfigKey thresholdConfigKey() {
        return null;
    }

    @Override
    public String findTargetAdminPath(String targetKey) {
        return "/admin/ai-calls";
    }

    // 알림은 하루(서울 날짜) 1번: 한도에 닿은 상태는 그날 끝까지 이어짐 (#296)
    @Override
    public boolean isRenotificationBlocked(Instant lastNotifiedAt, Instant now, Duration cooldown) {
        return LocalDate.ofInstant(lastNotifiedAt, SeoulCalendar.SEOUL)
                .equals(LocalDate.ofInstant(now, SeoulCalendar.SEOUL));
    }

    @Override
    public List<HealthCheckResult> check(HealthCheckContext context) {
        LocalDate today = LocalDate.ofInstant(context.now(), SeoulCalendar.SEOUL);
        return Stream.of(
                        judge(context, DAILY_BUDGET_TARGET_KEY, "AI 하루 예산", aiBudgetGuard::isDailyBudgetReached,
                                "오늘 AI 예산을 다 써서 AI 처리를 쉬어요."),
                        judge(context, MONTHLY_BUDGET_TARGET_KEY, "AI 이번 달 예산",
                                () -> aiBudgetGuard.findMonthlyBudgetStatus().isExhausted(),
                                "이번 달 AI 예산을 다 써서 AI 처리를 쉬어요."),
                        judge(context, SUMMARY_LIMIT_TARGET_KEY, "기사 요약 하루 상한", () -> isSummaryLimitReached(today),
                                "오늘 기사 요약 호출 상한에 닿아 요약을 쉬어요."),
                        judge(context, PAPER_LIMIT_TARGET_KEY, "논문 요약 하루 상한",
                                () -> paperSummaryProcessService.isDailyLimitReached(today),
                                "오늘 논문 요약 호출 상한에 닿아 요약을 쉬어요."))
                .flatMap(List::stream)
                .toList();
    }

    // 감시를 끈 대상은 결과 없음
    private static List<HealthCheckResult> judge(HealthCheckContext context, String targetKey, String targetLabel,
                                                 BooleanSupplier isReached, String reachedSummary) {
        if (!context.isEnabledFor(targetKey)) {
            return List.of();
        }
        return List.of(isReached.getAsBoolean()
                ? HealthCheckResult.abnormal(targetKey, targetLabel, HealthSeverity.WARNING, reachedSummary, "")
                : HealthCheckResult.normal(targetKey, targetLabel, "아직 여유가 있어요.", ""));
    }

    // 오늘(서울 날짜) 게시된 사용량만 봄
    private boolean isSummaryLimitReached(LocalDate today) {
        ArticleSummaryDailyUsage usage = articleSummaryUsageBoard.currentDailyUsage();
        return today.equals(usage.seoulDate()) && usage.dailyLimit() > 0 && usage.isDailyLimitReached();
    }
}
