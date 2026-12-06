package __APP_PACKAGE__.widget

import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/**
 * 서버 요약 읽기: GET {summaryUrl} > {data: {urgentTodayCount, latestUrgent: {id, title} | null}} (공개 API, 인증 없음)
 * 실패(연결·시간 초과·상태 코드·모양)는 예외로 던져 호출한 쪽이 마지막 값을 보이게 함
 */
object UrgentSummaryClient {

    // 연결·읽기 제한 시간 (단위: 밀리초, goAsync 응답 한도 10초 안: 4초 + 4초)
    private const val REQUEST_TIMEOUT_MILLISECONDS = 4_000

    fun fetchSummary(summaryUrl: String, nowMillis: Long): UrgentSummary {
        val connection = URL(summaryUrl).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = REQUEST_TIMEOUT_MILLISECONDS
            connection.readTimeout = REQUEST_TIMEOUT_MILLISECONDS
            connection.setRequestProperty("Accept", "application/json")
            val statusCode = connection.responseCode
            if (statusCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("summary request rejected : status $statusCode")
            }
            val responseBody = connection.inputStream.bufferedReader().use { it.readText() }
            return parseSummary(responseBody, nowMillis)
        } finally {
            connection.disconnect()
        }
    }

    /** 응답 본문 > 요약 (data 없음·숫자 아님은 JSONException) */
    private fun parseSummary(responseBody: String, nowMillis: Long): UrgentSummary {
        val data = JSONObject(responseBody).getJSONObject("data")
        val latestUrgent = if (data.isNull("latestUrgent")) null else data.getJSONObject("latestUrgent")
        return UrgentSummary(
            urgentTodayCount = data.getLong("urgentTodayCount"),
            latestArticleId = latestUrgent?.getLong("id"),
            latestTitle = latestUrgent?.getString("title"),
            fetchedAtMillis = nowMillis,
        )
    }
}
