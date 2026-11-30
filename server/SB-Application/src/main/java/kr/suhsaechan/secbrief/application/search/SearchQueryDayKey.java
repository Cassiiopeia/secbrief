package kr.suhsaechan.secbrief.application.search;

import java.time.LocalDate;

/**
 * 검색어 집계 칸 1개: 서울 날짜 + 집계 키 (search_query_daily 기본 키)
 */
public record SearchQueryDayKey(LocalDate searchDate, String queryKey) {
}
