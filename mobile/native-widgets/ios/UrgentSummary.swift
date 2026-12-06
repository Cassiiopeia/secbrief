import Foundation

/// 위젯에 보이는 요약: 오늘 긴급 수, 최근 긴급 1건 (없으면 번호·제목 nil), 서버에서 받은 시각
struct UrgentSummary: Codable, Equatable {
    let urgentTodayCount: Int
    let latestArticleId: Int64?
    let latestTitle: String?
    let fetchedAt: Date
}

/// 서버 요약 응답: {data: {urgentTodayCount, latestUrgent: {id, title} | null}}
private struct UrgentSummaryResponse: Decodable {
    struct Payload: Decodable {
        struct LatestUrgent: Decodable {
            let id: Int64
            let title: String
        }
        let urgentTodayCount: Int
        let latestUrgent: LatestUrgent?
    }
    let data: Payload
}

enum UrgentSummaryError: Error {
    case invalidUrl
    case rejectedStatus(Int)
}

/// 서버 요약 읽기 (공개 API, 인증 없음): 실패는 throw 해서 호출한 쪽이 마지막 값을 보이게 함
enum UrgentSummaryClient {

    static func fetchSummary(now: Date = Date()) async throws -> UrgentSummary {
        guard let url = URL(string: UrgentWidgetSettings.summaryUrl) else { throw UrgentSummaryError.invalidUrl }
        var request = URLRequest(url: url)
        request.timeoutInterval = TimeInterval(UrgentWidgetSettings.requestTimeoutSeconds)
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        let (responseBody, response) = try await URLSession.shared.data(for: request)
        if let httpResponse = response as? HTTPURLResponse, httpResponse.statusCode != 200 {
            throw UrgentSummaryError.rejectedStatus(httpResponse.statusCode)
        }
        let decoded = try JSONDecoder().decode(UrgentSummaryResponse.self, from: responseBody)
        return UrgentSummary(
            urgentTodayCount: decoded.data.urgentTodayCount,
            latestArticleId: decoded.data.latestUrgent?.id,
            latestTitle: decoded.data.latestUrgent?.title,
            fetchedAt: now
        )
    }
}

/// 마지막 성공 값 저장 (확장 안 UserDefaults): 갱신에 실패해도 이 값을 그대로 보임
enum UrgentSummaryStore {
    private static let storageKey = "secbrief.urgentWidget.lastSummary"

    static func readLastSummary() -> UrgentSummary? {
        guard let storedData = UserDefaults.standard.data(forKey: storageKey) else { return nil }
        return try? JSONDecoder().decode(UrgentSummary.self, from: storedData)
    }

    static func saveSummary(_ summary: UrgentSummary) {
        guard let encoded = try? JSONEncoder().encode(summary) else { return }
        UserDefaults.standard.set(encoded, forKey: storageKey)
    }
}
