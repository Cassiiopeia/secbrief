import SwiftUI
import WidgetKit

/// 타임라인 항목 1개: 보일 요약(없으면 한 번도 못 받음), 이번 갱신 실패 여부
struct UrgentWidgetEntry: TimelineEntry {
    let date: Date
    let summary: UrgentSummary?
    let isRefreshFailed: Bool

    /// 누르면 열 링크: 기사가 있으면 secbrief:///a/{id}, 없으면 앱 열기
    var tapUrl: URL? {
        if let articleId = summary?.latestArticleId,
           let articleUrl = URL(string: UrgentWidgetSettings.articleLinkPrefix + String(articleId)) {
            return articleUrl
        }
        return URL(string: UrgentWidgetSettings.appHomeLink)
    }
}

/// 위젯 문구 (해요체·긍정형): Android 위젯과 같은 문구
enum UrgentWidgetTexts {
    static let displayName = "긴급 취약점"
    static let description = "오늘 올라온 긴급 취약점 수와 가장 최근 소식을 보여 줘요."
    static let noUrgent = "지금은 긴급 소식이 없어요"
    static let loadFailed = "소식을 불러오지 못했어요"
    // 앱 오류 화면과 같은 코드 (src/core/error/app-failure.ts NETWORK_ERROR_CODE)
    static let errorCode = "APP_NETWORK"
    static let galleryTitle = "새 긴급 취약점 제목이 여기에 보여요"

    static func count(_ urgentTodayCount: Int) -> String { "\(urgentTodayCount)건" }

    static func asOf(_ fetchedAt: Date, isRefreshFailed: Bool) -> String {
        let asOfText = "\(formatAsOf(fetchedAt)) 기준"
        return isRefreshFailed ? "갱신하지 못했어요\n\(asOfText)" : asOfText
    }

    /// 기준 시각: 오늘이면 14:30, 아니면 12월 6일 23:40 (자정 넘긴 값이 오늘로 보이지 않게)
    private static func formatAsOf(_ fetchedAt: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "ko_KR")
        formatter.dateFormat = Calendar.current.isDateInToday(fetchedAt) ? "HH:mm" : "M월 d일 HH:mm"
        return formatter.string(from: fetchedAt)
    }
}

struct UrgentWidgetProvider: TimelineProvider {

    func placeholder(in context: Context) -> UrgentWidgetEntry { galleryEntry() }

    func getSnapshot(in context: Context, completion: @escaping (UrgentWidgetEntry) -> Void) {
        // 위젯 고르는 화면(미리보기)은 예시, 그 밖은 저장된 마지막 값
        let lastSummary = UrgentSummaryStore.readLastSummary()
        if context.isPreview || lastSummary == nil {
            completion(galleryEntry())
        } else {
            completion(UrgentWidgetEntry(date: Date(), summary: lastSummary, isRefreshFailed: false))
        }
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<UrgentWidgetEntry>) -> Void) {
        Task {
            let now = Date()
            let entry: UrgentWidgetEntry
            do {
                let refreshedSummary = try await UrgentSummaryClient.fetchSummary(now: now)
                UrgentSummaryStore.saveSummary(refreshedSummary)
                entry = UrgentWidgetEntry(date: now, summary: refreshedSummary, isRefreshFailed: false)
            } catch {
                // 실패하면 마지막 값 + "갱신하지 못했어요" (값이 없으면 안내 + 에러 코드)
                entry = UrgentWidgetEntry(date: now, summary: UrgentSummaryStore.readLastSummary(), isRefreshFailed: true)
            }
            let nextRefreshDate = now.addingTimeInterval(TimeInterval(UrgentWidgetSettings.refreshIntervalMinutes * 60))
            completion(Timeline(entries: [entry], policy: .after(nextRefreshDate)))
        }
    }

    /// 위젯 고르는 화면용 예시 값 (실제 기사가 아님)
    private func galleryEntry() -> UrgentWidgetEntry {
        let gallerySummary = UrgentSummary(urgentTodayCount: 3, latestArticleId: nil,
                                           latestTitle: UrgentWidgetTexts.galleryTitle, fetchedAt: Date())
        return UrgentWidgetEntry(date: Date(), summary: gallerySummary, isRefreshFailed: false)
    }
}

struct UrgentWidgetView: View {
    @Environment(\.widgetFamily) private var widgetFamily
    @Environment(\.colorScheme) private var colorScheme
    let entry: UrgentWidgetEntry

    private var palette: UrgentWidgetPalette { colorScheme == .dark ? .dark : .light }

    var body: some View {
        content
            .widgetURL(entry.tapUrl)
            .urgentWidgetBackground(palette.background)
    }

    @ViewBuilder
    private var content: some View {
        if widgetFamily == .systemMedium {
            HStack(alignment: .top, spacing: 16) {
                VStack(alignment: .leading, spacing: 6) {
                    badge
                    countText
                    Spacer(minLength: 0)
                }
                VStack(alignment: .leading, spacing: 4) {
                    messageText(lineLimit: 3)
                    Spacer(minLength: 0)
                    statusText
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        } else {
            VStack(alignment: .leading, spacing: 4) {
                badge
                countText
                // 갱신 실패 줄은 날짜까지 붙어 길어서 2줄로 쓰고, 그만큼 제목은 1줄로 줄임 (소형)
                messageText(lineLimit: entry.isRefreshFailed ? 1 : 2)
                Spacer(minLength: 0)
                statusText
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private var badge: some View {
        Text(UrgentWidgetTexts.displayName)
            .font(.system(size: 11, weight: .bold))
            .foregroundColor(palette.badgeText)
            .padding(.horizontal, 8)
            .padding(.vertical, 2)
            .background(palette.badgeBackground)
            .clipShape(Capsule())
    }

    @ViewBuilder
    private var countText: some View {
        if let summary = entry.summary {
            Text(UrgentWidgetTexts.count(summary.urgentTodayCount))
                .font(.system(size: 32, weight: .bold))
                .foregroundColor(palette.countText)
        }
    }

    private func messageText(lineLimit: Int) -> some View {
        Text(entry.summary == nil ? UrgentWidgetTexts.loadFailed : (entry.summary?.latestTitle ?? UrgentWidgetTexts.noUrgent))
            .font(.system(size: 14))
            .foregroundColor(palette.primaryText)
            .lineLimit(lineLimit)
    }

    private var statusText: some View {
        Text(statusLine)
            .font(.system(size: 11))
            .foregroundColor(palette.secondaryText)
            .lineLimit(entry.isRefreshFailed ? 2 : 1)
    }

    private var statusLine: String {
        guard let summary = entry.summary else { return UrgentWidgetTexts.errorCode }
        return UrgentWidgetTexts.asOf(summary.fetchedAt, isRefreshFailed: entry.isRefreshFailed)
    }
}

extension View {
    /// iOS 17 부터는 컨테이너 바탕(여백까지 채움), 그 전에는 일반 바탕
    @ViewBuilder
    fileprivate func urgentWidgetBackground(_ color: Color) -> some View {
        if #available(iOS 17.0, *) {
            containerBackground(color, for: .widget)
        } else {
            padding().background(color)
        }
    }
}

@main
struct UrgentSummaryWidget: Widget {
    let kind = "SecBriefUrgentWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: UrgentWidgetProvider()) { entry in
            UrgentWidgetView(entry: entry)
        }
        .configurationDisplayName(UrgentWidgetTexts.displayName)
        .description(UrgentWidgetTexts.description)
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}
