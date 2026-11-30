package kr.suhsaechan.secbrief.advisory.paper.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 주간 연구 트렌드: 주(서울 월요일 ~ 일요일), 전체·지난주 논문 수, 분야별 (논문 많은 순), 고를 수 있는 주 (최신순)
 * 트렌드가 아직 없으면 weekStartDate·weekEndDate null, topics 빈 목록
 */
public record PaperTrendResponse(LocalDate weekStartDate, LocalDate weekEndDate, int totalPaperCount,
                                 int previousWeekTotalCount, List<PaperTrendTopicResponse> topics,
                                 List<LocalDate> availableWeekStartDates) {
}
