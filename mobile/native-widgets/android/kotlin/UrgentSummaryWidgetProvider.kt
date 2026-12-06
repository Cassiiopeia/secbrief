package __APP_PACKAGE__.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import __APP_PACKAGE__.R

/**
 * 홈 화면 위젯(오늘 긴급 취약점 수 + 최근 1건): 갱신 때마다 저장된 마지막 값 먼저 그림 > 서버에서 새 값 받아 다시 그림
 * 실패하면 마지막 값 + "갱신하지 못했어요" 줄, 값이 한 번도 없으면 안내 + 에러 코드. 누르면 그 기사(없으면 앱)
 */
class UrgentSummaryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val store = UrgentSummaryStore(context)
        val lastSummary = store.readLastSummary()
        // 마지막 값 즉시 그림 (서버 응답을 기다리는 동안 빈 위젯이 보이지 않게)
        renderAll(context, appWidgetManager, appWidgetIds, lastSummary, isRefreshFailed = false)

        // 갱신 요청은 방송 수신 스레드 밖에서 (goAsync 로 응답 한도 10초까지 연장)
        val pendingResult = goAsync()
        thread {
            try {
                val refreshedSummary = runCatching {
                    UrgentSummaryClient.fetchSummary(
                        context.getString(R.string.secbrief_widget_summary_url), System.currentTimeMillis())
                }.getOrNull()
                if (refreshedSummary != null) store.saveSummary(refreshedSummary)
                renderAll(context, appWidgetManager, appWidgetIds, refreshedSummary ?: lastSummary,
                    isRefreshFailed = refreshedSummary == null)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun renderAll(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        summary: UrgentSummary?,
        isRefreshFailed: Boolean,
    ) {
        val remoteViews = createRemoteViews(context, summary, isRefreshFailed)
        appWidgetManager.updateAppWidget(appWidgetIds, remoteViews)
    }

    private fun createRemoteViews(context: Context, summary: UrgentSummary?, isRefreshFailed: Boolean): RemoteViews {
        val remoteViews = RemoteViews(context.packageName, R.layout.secbrief_widget_urgent)
        if (summary == null) {
            // 한 번도 못 받음: 안내 + 에러 코드 (앱 오류 화면과 같은 코드)
            remoteViews.setViewVisibility(R.id.secbrief_widget_count, View.GONE)
            remoteViews.setTextViewText(R.id.secbrief_widget_message, context.getString(R.string.secbrief_widget_load_failed))
            remoteViews.setTextViewText(R.id.secbrief_widget_status, context.getString(R.string.secbrief_widget_error_code))
        } else {
            remoteViews.setViewVisibility(R.id.secbrief_widget_count, View.VISIBLE)
            remoteViews.setTextViewText(R.id.secbrief_widget_count,
                context.getString(R.string.secbrief_widget_count, summary.urgentTodayCount))
            remoteViews.setTextViewText(R.id.secbrief_widget_message,
                summary.latestTitle ?: context.getString(R.string.secbrief_widget_no_urgent))
            val asOfText = context.getString(
                if (isRefreshFailed) R.string.secbrief_widget_failed_as_of else R.string.secbrief_widget_as_of,
                formatAsOf(summary.fetchedAtMillis))
            remoteViews.setTextViewText(R.id.secbrief_widget_status, asOfText)
        }
        // 갱신 실패 줄은 날짜까지 붙어 길어서 2줄로 쓰고, 그만큼 제목은 1줄로 줄임
        remoteViews.setInt(R.id.secbrief_widget_message, "setMaxLines", if (isRefreshFailed) 1 else 2)
        remoteViews.setInt(R.id.secbrief_widget_status, "setMaxLines", if (isRefreshFailed) 2 else 1)
        remoteViews.setOnClickPendingIntent(R.id.secbrief_widget_root, createTapIntent(context, summary?.latestArticleId))
        return remoteViews
    }

    /** 누르면: 기사가 있으면 앱 스킴 링크 secbrief:///a/{id} (앱 +native-intent 가 기사 상세로 바꿈), 없으면 앱 열기 */
    private fun createTapIntent(context: Context, latestArticleId: Long?): PendingIntent {
        val intent = if (latestArticleId != null) {
            Intent(Intent.ACTION_VIEW, Uri.parse(context.getString(R.string.secbrief_widget_article_link_prefix) + latestArticleId))
                .setPackage(context.packageName)
        } else {
            context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, TAP_REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** 기준 시각: 오늘이면 14:30, 아니면 12월 6일 23:40 (자정 넘긴 값이 오늘로 보이지 않게) */
    private fun formatAsOf(fetchedAtMillis: Long): String {
        val isToday = isSameDay(fetchedAtMillis, System.currentTimeMillis())
        val pattern = if (isToday) "HH:mm" else "M월 d일 HH:mm"
        return SimpleDateFormat(pattern, Locale.KOREA).format(Date(fetchedAtMillis))
    }

    private fun isSameDay(firstMillis: Long, secondMillis: Long): Boolean {
        val first = Calendar.getInstance().apply { timeInMillis = firstMillis }
        val second = Calendar.getInstance().apply { timeInMillis = secondMillis }
        return first.get(Calendar.YEAR) == second.get(Calendar.YEAR) &&
            first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR)
    }

    private companion object {
        const val TAP_REQUEST_CODE = 0
    }
}
