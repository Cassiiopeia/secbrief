package kr.suhsaechan.secbrief.web.share;

import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.collector.KevCatalogParser;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
class WeeklySecurityReportQuery {
    private static final List<ArticleKind> REPORT_KINDS = List.of(ArticleKind.ADVISORY, ArticleKind.VULNERABILITY);

    private final ArticleRepository articles;
    private final Clock clock;

    LocalDate currentWeekStart() {
        return SeoulCalendar.toSeoulDate(SeoulCalendar.startOfWeek(clock.instant()));
    }

    @Transactional(readOnly = true)
    public List<Entry> findEntries(LocalDate start) {
        LocalDate end = start.plusWeeks(1);
        return articles.findWeeklySecurityReportArticles(REPORT_KINDS, start, end,
                        start.atStartOfDay(SeoulCalendar.SEOUL).toInstant(), end.atStartOfDay(SeoulCalendar.SEOUL).toInstant())
                .stream().map(article -> toEntry(article, start, end)).flatMap(Optional::stream)
                .sorted(Comparator.comparing(Entry::kev).thenComparing(Entry::date).reversed())
                .toList();
    }

    private static Optional<Entry> toEntry(Article article, LocalDate start, LocalDate end) {
        LocalDate addedDate = article.getKevAddedDate();
        boolean kev = article.isKev() && addedDate != null && !addedDate.isBefore(start) && addedDate.isBefore(end);
        String cveId = article.getCveId();
        // 대표 출처가 NVD여도 새 등재 건은 CISA 원문으로 연결해요.
        String sourceUrl = kev && cveId != null ? KevCatalogParser.toPublicCatalogUrl(cveId) : article.getOriginalUrl();
        if (!isWebLink(sourceUrl)) {
            return Optional.empty();
        }
        String translated = article.getAiAnalysisState().getTranslatedTitle();
        String title = translated == null || translated.isBlank() ? article.getTitle() : translated;
        return Optional.of(new Entry(title, cveId, kev,
                kev ? addedDate : SeoulCalendar.toSeoulDate(article.getPublishedAt()),
                kev && cveId != null ? KevCatalogParser.PUBLISHER_NAME : article.getPublisherName(), sourceUrl));
    }

    private static boolean isWebLink(String value) {
        if (value == null) {
            return false;
        }
        try {
            URI uri = URI.create(value);
            return uri.getHost() != null && uri.getUserInfo() == null
                    && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    record Entry(String title, String cveId, boolean kev, LocalDate date, String sourceName, String sourceUrl) {
    }
}
