package kr.suhsaechan.secbrief.advisory.dto;

/**
 * 홈 화면 위젯 요약: 서울 오늘 게시된 긴급 기사 수, 72시간 안 가장 최근 긴급 1건 (없으면 null)
 * 위젯이 갱신마다 부르는 가벼운 응답이라 기사 전체 대신 번호·제목만 싣는다
 */
public record WidgetSummaryResponse(
        long urgentTodayCount,
        LatestUrgent latestUrgent
) {

    /**
     * 위젯에서 누를 기사: 번호(앱 링크 /a/{id}), 제목 (AI 한국어 제목, 없으면 원문 제목)
     */
    public record LatestUrgent(Long id, String title) {
    }
}
