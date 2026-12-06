package __APP_PACKAGE__.widget

/**
 * 위젯에 보이는 요약: 오늘 긴급 수, 최근 긴급 1건 (없으면 번호·제목 null), 서버에서 받은 시각
 */
data class UrgentSummary(
    val urgentTodayCount: Long,
    val latestArticleId: Long?,
    val latestTitle: String?,
    val fetchedAtMillis: Long,
)
