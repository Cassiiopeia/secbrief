package kr.suhsaechan.secbrief.application.admin.briefing.quality;

import java.util.List;

/**
 * 일괄 점검에서 제목·사실 값만 대조하는 켜진 출처 이름 2묶음: 원문 글을 다시 받지 않는 곳, 게시자 요약만 받는 곳 (출처 id 순)
 */
public record AdminBriefingQualityFactsOnlySources(List<String> notRefetchedSourceNames,
                                                   List<String> publisherSummarySourceNames) {
}
