package __APP_PACKAGE__.widget

import android.content.Context

/**
 * 위젯 요약 저장: 마지막 성공 값 + 받은 시각 (갱신에 실패해도 이 값을 그대로 보임)
 */
class UrgentSummaryStore(context: Context) {

    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** 마지막 성공 값, 한 번도 못 받았으면 null */
    fun readLastSummary(): UrgentSummary? {
        if (!preferences.contains(KEY_FETCHED_AT_MILLIS)) return null
        val latestArticleId = preferences.getLong(KEY_LATEST_ARTICLE_ID, NO_ARTICLE_ID)
        return UrgentSummary(
            urgentTodayCount = preferences.getLong(KEY_URGENT_TODAY_COUNT, 0L),
            latestArticleId = if (latestArticleId == NO_ARTICLE_ID) null else latestArticleId,
            latestTitle = preferences.getString(KEY_LATEST_TITLE, null),
            fetchedAtMillis = preferences.getLong(KEY_FETCHED_AT_MILLIS, 0L),
        )
    }

    fun saveSummary(summary: UrgentSummary) {
        preferences.edit()
            .putLong(KEY_URGENT_TODAY_COUNT, summary.urgentTodayCount)
            .putLong(KEY_LATEST_ARTICLE_ID, summary.latestArticleId ?: NO_ARTICLE_ID)
            .putString(KEY_LATEST_TITLE, summary.latestTitle)
            .putLong(KEY_FETCHED_AT_MILLIS, summary.fetchedAtMillis)
            .apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "secbrief_urgent_widget"
        const val KEY_URGENT_TODAY_COUNT = "urgentTodayCount"
        const val KEY_LATEST_ARTICLE_ID = "latestArticleId"
        const val KEY_LATEST_TITLE = "latestTitle"
        const val KEY_FETCHED_AT_MILLIS = "fetchedAtMillis"
        // 최근 긴급 기사가 없을 때의 저장값
        const val NO_ARTICLE_ID = -1L
    }
}
