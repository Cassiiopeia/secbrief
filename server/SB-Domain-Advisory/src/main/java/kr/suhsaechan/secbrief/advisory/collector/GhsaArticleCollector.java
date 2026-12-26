package kr.suhsaechan.secbrief.advisory.collector;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * GitHub 보안 권고 수집기: 최근 갱신순 100건씩, since 이전 갱신이 나올 때까지(최대 3쪽) > since 이후 게시·검토분
 * 인증 없음 (시간당 60회 한도, 출처 주기 2시간이라 최대 3회/2시간), 조건부 요청은 쓰지 않음
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GhsaArticleCollector implements ArticleCollector {

    // 한 페이지 최대 건수
    public static final int RESULTS_PER_PAGE = 100;
    // 수집 1회에 읽는 쪽 상한 (GitHub 가 옛 권고를 한꺼번에 갱신해도 새 권고가 밀려나지 않게)
    private static final int MAXIMUM_PAGE_COUNT = 3;
    // feedUrl 에 이미 쿼리(type, severity)가 있어 & 로 이음
    // 갱신순: 게시 며칠 뒤 검토돼 목록에 뜨는 권고도 첫 페이지에 옴 (#443)
    private static final String PAGE_QUERY = "&per_page=" + RESULTS_PER_PAGE + "&sort=updated&direction=desc";
    private static final Map<String, String> GITHUB_API_HEADERS = Map.of(
            "Accept", "application/vnd.github+json",
            "X-GitHub-Api-Version", "2022-11-28");

    private final FeedHttpClient feedHttpClient;

    @Override
    public FeedFormat supportedFeedFormat() {
        return FeedFormat.GHSA_API;
    }

    @Override
    public CollectOutcome collect(Source source, Instant since) {
        List<CollectedArticle> articlesSince = new ArrayList<>();
        String pageUrl = source.getFeedUrl() + PAGE_QUERY;
        for (int pageNumber = 1; pageUrl != null; pageNumber++) {
            FeedFetchResult page = feedHttpClient.fetchPage(pageUrl, GITHUB_API_HEADERS);
            GhsaAdvisoryParser.GhsaAdvisoryPage parsedPage =
                    GhsaAdvisoryParser.parsePage(new ByteArrayInputStream(page.body()), since);
            articlesSince.addAll(parsedPage.articles());
            pageUrl = hasUnreadUpdates(parsedPage, since) ? page.nextPageUrl() : null;
            // 상한까지 읽고도 남으면 빠진 권고가 있을 수 있음
            if (pageUrl != null && pageNumber == MAXIMUM_PAGE_COUNT) {
                log.warn("[article collect] ghsa pages exhausted : pages={}, size={}", pageNumber, articlesSince.size());
                pageUrl = null;
            }
        }
        return CollectOutcome.ofArticles(articlesSince);
    }

    // 쪽의 마지막 갱신 시각이 아직 since 이후면 다음 쪽에도 새 권고가 있을 수 있음
    private static boolean hasUnreadUpdates(GhsaAdvisoryParser.GhsaAdvisoryPage page, Instant since) {
        return since != null && page.lastUpdatedAt() != null && !page.lastUpdatedAt().isBefore(since);
    }
}
