package kr.suhsaechan.secbrief.application.admin.paper;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.paper.PaperTopic;
import kr.suhsaechan.secbrief.advisory.paper.PaperTopicRepository;
import kr.suhsaechan.secbrief.advisory.paper.PaperTrendWeek;
import kr.suhsaechan.secbrief.advisory.paper.PaperTrendWeekRepository;
import kr.suhsaechan.secbrief.application.paper.PaperTrendService;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 주간 트렌드 관리 (#193): 주 목록, 주의 분야별 행, 다시 만들기, 단락 고치기·게시·숨기기
 * 바꾼 내용은 감사 기록 (대상 = 트렌드 행 id, 다시 만들기는 주 월요일)
 */
@Service
@RequiredArgsConstructor
public class AdminPaperTrendService {

    // 단락 최대 글자 수 (관리자 편집)
    public static final int MAXIMUM_TREND_SUMMARY_LENGTH = 1000;

    private final PaperTrendWeekRepository paperTrendWeekRepository;
    private final PaperTopicRepository paperTopicRepository;
    private final AdminPaperQueryRepository adminPaperQueryRepository;
    private final PaperTrendService paperTrendService;
    private final AdminAuditService adminAuditService;
    private final Clock clock;

    /** 트렌드가 있는 주 (최신순) */
    @Transactional(readOnly = true)
    public List<LocalDate> findWeekStartDates() {
        return paperTrendWeekRepository.findWeekStartDates();
    }

    /** 끝난 가장 최근 주 월요일 (다시 만들기 기본값) */
    public LocalDate findLastCompletedWeekStartDate() {
        return PaperTrendService.toLastCompletedWeekStartDate(clock.instant());
    }

    /** 주 1개의 분야별 행 (분야 순서대로, 분야 이름·대표 논문 링크 포함) */
    @Transactional(readOnly = true)
    public List<AdminPaperTrendRow> findWeekRows(LocalDate weekStartDate) {
        List<PaperTopic> topics = paperTopicRepository.findAllByOrderByDisplayOrderAscIdAsc();
        Map<String, Integer> topicOrderByCode = topics.stream()
                .collect(Collectors.toMap(PaperTopic::getCode, PaperTopic::getDisplayOrder));
        Map<String, String> topicNameByCode = topics.stream()
                .collect(Collectors.toMap(PaperTopic::getCode, PaperTopic::getName));
        List<PaperTrendWeek> trendWeeks = paperTrendWeekRepository.findAllByWeekStartDate(weekStartDate);
        Map<Long, AdminPaperLink> linkById = adminPaperQueryRepository.findLinksById(trendWeeks.stream()
                .flatMap(trendWeek -> trendWeek.getRepresentativePaperIdList().stream()).collect(Collectors.toSet()));
        return trendWeeks.stream()
                .sorted(Comparator.comparing(trendWeek -> topicOrderByCode.getOrDefault(trendWeek.getTopicCode(),
                        Integer.MAX_VALUE)))
                .map(trendWeek -> toRow(trendWeek, topicNameByCode, linkById))
                .toList();
    }

    /** 다시 만들기: 주 월요일로 맞춤 > 건수·대표 논문 저장 > AI 단락 초안 (게시·관리자가 고친 단락은 그대로) */
    public int generateWeek(LocalDate weekStartDate, String adminUsername) {
        LocalDate mondayDate = toMonday(weekStartDate);
        int writtenCount = paperTrendService.generateWeek(mondayDate);
        adminAuditService.record(adminUsername, AdminAuditAction.PAPER_TREND_GENERATE, mondayDate.toString(),
                "written=" + writtenCount);
        return writtenCount;
    }

    /** 단락 고치기: 빈 값 > 단락 없음, 1000자 초과 > PAPER_TREND_SUMMARY_TOO_LONG (상태는 그대로) */
    @Transactional
    public PaperTrendWeek editSummary(long trendWeekId, String trendSummary, String adminUsername) {
        if (trendSummary != null && trendSummary.trim().length() > MAXIMUM_TREND_SUMMARY_LENGTH) {
            throw new CustomException(ErrorCode.PAPER_TREND_SUMMARY_TOO_LONG);
        }
        PaperTrendWeek trendWeek = findTrendWeek(trendWeekId);
        trendWeek.editSummary(trendSummary, adminUsername);
        adminAuditService.record(adminUsername, AdminAuditAction.PAPER_TREND_EDIT, String.valueOf(trendWeekId),
                "length=" + (trendWeek.getTrendSummary() == null ? 0 : trendWeek.getTrendSummary().length()));
        return trendWeek;
    }

    @Transactional
    public PaperTrendWeek publish(long trendWeekId, String adminUsername) {
        PaperTrendWeek trendWeek = findTrendWeek(trendWeekId);
        trendWeek.publish(adminUsername, clock.instant());
        adminAuditService.record(adminUsername, AdminAuditAction.PAPER_TREND_PUBLISH, String.valueOf(trendWeekId),
                "week=" + trendWeek.getWeekStartDate() + ", topic=" + trendWeek.getTopicCode());
        return trendWeek;
    }

    @Transactional
    public PaperTrendWeek hide(long trendWeekId, String adminUsername) {
        PaperTrendWeek trendWeek = findTrendWeek(trendWeekId);
        trendWeek.hideSummary(adminUsername);
        adminAuditService.record(adminUsername, AdminAuditAction.PAPER_TREND_HIDE, String.valueOf(trendWeekId),
                "week=" + trendWeek.getWeekStartDate() + ", topic=" + trendWeek.getTopicCode());
        return trendWeek;
    }

    /** 화면 주 값(yyyy-MM-dd) > 그 주 월요일 (없거나 깨진 값은 null) */
    public static LocalDate parseWeekStartDate(String week) {
        if (week == null || week.isBlank()) {
            return null;
        }
        try {
            return toMonday(LocalDate.parse(week.trim()));
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private static LocalDate toMonday(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private PaperTrendWeek findTrendWeek(long trendWeekId) {
        return paperTrendWeekRepository.findById(trendWeekId)
                .orElseThrow(() -> new CustomException(ErrorCode.PAPER_TREND_NOT_FOUND));
    }

    private static AdminPaperTrendRow toRow(PaperTrendWeek trendWeek, Map<String, String> topicNameByCode,
                                            Map<Long, AdminPaperLink> linkById) {
        List<AdminPaperLink> representativePapers = trendWeek.getRepresentativePaperIdList().stream()
                .map(linkById::get).filter(Objects::nonNull).toList();
        return new AdminPaperTrendRow(trendWeek.getId(), trendWeek.getTopicCode(),
                topicNameByCode.getOrDefault(trendWeek.getTopicCode(), trendWeek.getTopicCode()), trendWeek.getPaperCount(),
                trendWeek.getPreviousWeekCount(), trendWeek.getStatus(), trendWeek.getTrendSummary(), representativePapers,
                trendWeek.getGeneratedAt(), trendWeek.getPublishedAt(), trendWeek.getEditedBy());
    }
}
