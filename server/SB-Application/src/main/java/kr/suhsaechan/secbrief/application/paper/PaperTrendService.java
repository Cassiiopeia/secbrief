package kr.suhsaechan.secbrief.application.paper;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperRepository;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummary;
import kr.suhsaechan.secbrief.advisory.paper.PaperTopic;
import kr.suhsaechan.secbrief.advisory.paper.PaperTopicCount;
import kr.suhsaechan.secbrief.advisory.paper.PaperTopicQueryService;
import kr.suhsaechan.secbrief.advisory.paper.PaperTrendWeek;
import kr.suhsaechan.secbrief.advisory.paper.PaperTrendWeekRepository;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperTrendInput;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperTrendInput.PaperTrendPaper;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperTrendWriter;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.application.ai.AiDailyBudgetGuard;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 주간 트렌드 만들기 (#193): 주(서울 월요일) 분야별 건수·지난주 건수·대표 논문 3편 저장 > 논문이 있는 분야마다 AI 단락 초안
 * 지난주(끝난 주) 행이 없으면 주기 작업이 1번 만들고, 관리자는 아무 주나 다시 만들 수 있음 (게시·관리자가 고친 단락은 덮지 않음)
 */
@Slf4j
@Service
public class PaperTrendService {

    // 대표 논문 수, 단락 입력에 싣는 논문 수 (최신 게시 먼저)
    static final int REPRESENTATIVE_PAPER_COUNT = 3;
    static final int TREND_INPUT_PAPER_COUNT = 15;

    private final PaperRepository paperRepository;
    private final PaperTrendWeekRepository paperTrendWeekRepository;
    private final PaperTopicQueryService paperTopicQueryService;
    private final PaperTrendWriter paperTrendWriter;
    private final AiDailyBudgetGuard aiDailyBudgetGuard;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public PaperTrendService(PaperRepository paperRepository, PaperTrendWeekRepository paperTrendWeekRepository,
                             PaperTopicQueryService paperTopicQueryService, PaperTrendWriter paperTrendWriter,
                             AiDailyBudgetGuard aiDailyBudgetGuard, PlatformTransactionManager transactionManager,
                             Clock clock) {
        this.paperRepository = paperRepository;
        this.paperTrendWeekRepository = paperTrendWeekRepository;
        this.paperTopicQueryService = paperTopicQueryService;
        this.paperTrendWriter = paperTrendWriter;
        this.aiDailyBudgetGuard = aiDailyBudgetGuard;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    /** 지난주(끝난 주) 트렌드가 없으면 만듦 (주기 작업), 반환: 만들었는지 */
    public boolean generateLastWeekIfMissing() {
        LocalDate lastWeekStartDate = toLastCompletedWeekStartDate(clock.instant());
        if (!paperTrendWeekRepository.findAllByWeekStartDate(lastWeekStartDate).isEmpty()) {
            return false;
        }
        generateWeek(lastWeekStartDate);
        return true;
    }

    /**
     * 주 1개 만들기: 건수·대표 논문 저장 (트랜잭션 1번) > 논문 있는 분야마다 단락 초안 (AI 호출은 트랜잭션 밖)
     * @return 단락을 쓴 분야 수
     */
    public int generateWeek(LocalDate weekStartDate) {
        List<PaperTopic> topics = paperTopicQueryService.findVisibleTopics();
        List<Long> trendWeekIdsToWrite = transactionTemplate.execute(status -> saveCounts(weekStartDate, topics));
        int writtenCount = 0;
        if (trendWeekIdsToWrite == null || !paperTrendWriter.isAvailable() || aiDailyBudgetGuard.isBudgetExhausted()) {
            return writtenCount;
        }
        Map<String, String> topicNameByCode = topics.stream()
                .collect(Collectors.toMap(PaperTopic::getCode, PaperTopic::getName));
        for (Long trendWeekId : trendWeekIdsToWrite) {
            try {
                writtenCount += writeSummary(trendWeekId, weekStartDate, topicNameByCode) ? 1 : 0;
            } catch (RuntimeException exception) {
                log.warn("[paper trend] write failed, stop : week={}, cause={}", weekStartDate,
                        exception.getClass().getSimpleName());
                break;
            }
        }
        log.info("[paper trend] generated : week={}, topics={}, written={}", weekStartDate, topics.size(), writtenCount);
        return writtenCount;
    }

    /** 끝난 가장 최근 주의 월요일 (서울) */
    public static LocalDate toLastCompletedWeekStartDate(Instant now) {
        return SeoulCalendar.toSeoulDate(SeoulCalendar.startOfWeek(now)).minusWeeks(1);
    }

    // 분야별 건수·지난주 건수·대표 논문 저장, 반환: 단락을 쓸 행 id (논문이 있고 아직 초안인 분야)
    private List<Long> saveCounts(LocalDate weekStartDate, List<PaperTopic> topics) {
        Instant weekStart = weekStartDate.atStartOfDay(SeoulCalendar.SEOUL).toInstant();
        Instant weekEnd = weekStartDate.plusWeeks(1).atStartOfDay(SeoulCalendar.SEOUL).toInstant();
        Instant previousWeekStart = weekStartDate.minusWeeks(1).atStartOfDay(SeoulCalendar.SEOUL).toInstant();
        Map<String, Long> countByTopic = toCountByTopic(paperRepository.countByTopicPublishedBetween(weekStart, weekEnd));
        Map<String, Long> previousCountByTopic =
                toCountByTopic(paperRepository.countByTopicPublishedBetween(previousWeekStart, weekStart));
        Instant generatedAt = clock.instant();
        List<Long> trendWeekIdsToWrite = new ArrayList<>();
        for (PaperTopic topic : topics) {
            int paperCount = countByTopic.getOrDefault(topic.getCode(), 0L).intValue();
            List<Long> representativePaperIds = paperRepository.findSummarizedInTopicBetween(topic.getCode(), weekStart,
                    weekEnd, Limit.of(REPRESENTATIVE_PAPER_COUNT)).stream().map(Paper::getId).toList();
            PaperTrendWeek trendWeek = paperTrendWeekRepository.findByWeekStartDateAndTopicCode(weekStartDate, topic.getCode())
                    .orElseGet(() -> PaperTrendWeek.create(weekStartDate, topic.getCode(), generatedAt));
            trendWeek.refreshCounts(paperCount, previousCountByTopic.getOrDefault(topic.getCode(), 0L).intValue(),
                    representativePaperIds, generatedAt);
            PaperTrendWeek savedTrendWeek = paperTrendWeekRepository.save(trendWeek);
            if (!representativePaperIds.isEmpty() && savedTrendWeek.getEditedBy() == null) {
                trendWeekIdsToWrite.add(savedTrendWeek.getId());
            }
        }
        return trendWeekIdsToWrite;
    }

    // 단락 1개: 그 주 그 분야 요약 > AI > 초안 저장 (그 사이 관리자가 고쳤으면 그대로)
    private boolean writeSummary(Long trendWeekId, LocalDate weekStartDate, Map<String, String> topicNameByCode) {
        PaperTrendWeek trendWeek = paperTrendWeekRepository.findById(trendWeekId).orElseThrow();
        Instant weekStart = weekStartDate.atStartOfDay(SeoulCalendar.SEOUL).toInstant();
        Instant weekEnd = weekStartDate.plusWeeks(1).atStartOfDay(SeoulCalendar.SEOUL).toInstant();
        List<PaperTrendPaper> trendPapers = paperRepository.findSummarizedInTopicBetween(trendWeek.getTopicCode(),
                        weekStart, weekEnd, Limit.of(TREND_INPUT_PAPER_COUNT)).stream()
                .flatMap(paper -> paper.findSummary().map(summary -> toTrendPaper(paper, summary)).stream())
                .toList();
        if (trendPapers.isEmpty()) {
            return false;
        }
        Optional<String> trendSummary = paperTrendWriter.write(new PaperTrendInput(
                topicNameByCode.getOrDefault(trendWeek.getTopicCode(), trendWeek.getTopicCode()), trendWeek.getPaperCount(),
                trendWeek.getPreviousWeekCount(), trendPapers));
        if (trendSummary.isEmpty()) {
            return false;
        }
        transactionTemplate.executeWithoutResult(status -> paperTrendWeekRepository.findById(trendWeekId)
                .ifPresent(storedTrendWeek -> storedTrendWeek.replaceDraftSummary(trendSummary.get())));
        return true;
    }

    private static PaperTrendPaper toTrendPaper(Paper paper, PaperSummary summary) {
        return new PaperTrendPaper(paper.getDisplayTitle(), summary.oneLine(), summary.result());
    }

    // 분야 없는 논문(요약 전)은 세지 않음
    private static Map<String, Long> toCountByTopic(List<PaperTopicCount> topicCounts) {
        return topicCounts.stream()
                .filter(topicCount -> topicCount.getTopicCode() != null)
                .collect(Collectors.toMap(PaperTopicCount::getTopicCode, PaperTopicCount::getPaperCount));
    }
}
