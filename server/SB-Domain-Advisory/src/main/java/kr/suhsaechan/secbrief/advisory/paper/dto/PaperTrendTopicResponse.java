package kr.suhsaechan.secbrief.advisory.paper.dto;

import java.util.List;

/**
 * 주간 트렌드 분야 1개: 이번 주·지난주 논문 수, 증감, 게시된 단락(없으면 null), 대표 논문(최대 3편)
 */
public record PaperTrendTopicResponse(String topicCode, String topicName, int paperCount, int previousWeekCount,
                                      int changeCount, String trendSummary,
                                      List<PaperSummaryResponse> representativePapers) {
}
