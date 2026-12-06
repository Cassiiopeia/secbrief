package kr.suhsaechan.secbrief.advisory.service;

import java.time.Clock;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.dto.WidgetSummaryResponse;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 홈 화면 위젯 요약: 오늘(서울 자정 이후) 긴급 기사 수 > 72시간 안 최근 긴급 1건
 * 철회된 기사는 둘 다 제외, 최근 1건 기준은 오늘 화면의 긴급 띠와 같음 (#325)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WidgetSummaryQueryService {

    private final ArticleRepository articleRepository;
    private final Clock clock;

    public WidgetSummaryResponse findWidgetSummary() {
        Instant now = clock.instant();
        long urgentTodayCount = articleRepository.count(
                toUrgentNotWithdrawnSince(SeoulCalendar.startOfToday(now)));
        WidgetSummaryResponse.LatestUrgent latestUrgent = articleRepository.findBy(
                        toUrgentNotWithdrawnSince(now.minus(TodayQueryService.URGENT_VISIBLE_DURATION)),
                        query -> query.sortBy(ArticleSpecifications.NEWEST_FIRST).limit(1).all())
                .stream().findFirst()
                .map(WidgetSummaryQueryService::toLatestUrgent)
                .orElse(null);
        return new WidgetSummaryResponse(urgentTodayCount, latestUrgent);
    }

    private static Specification<Article> toUrgentNotWithdrawnSince(Instant start) {
        return ArticleSpecifications.isUrgentPublishedSince(start).and(ArticleSpecifications.isNotWithdrawn());
    }

    // AI 한국어 제목이 있으면 그것, 없으면 원문 제목
    private static WidgetSummaryResponse.LatestUrgent toLatestUrgent(Article article) {
        String translatedTitle = article.getAiAnalysisState().getTranslatedTitle();
        String displayTitle = translatedTitle == null || translatedTitle.isBlank() ? article.getTitle() : translatedTitle;
        return new WidgetSummaryResponse.LatestUrgent(article.getId(), displayTitle);
    }
}
