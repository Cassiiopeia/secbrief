package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.collector.FeedHttpClient;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import lombok.extern.slf4j.Slf4j;

/**
 * 학회 연도 페이지 받기 공통 (USENIX, IEEE S&P, NDSS): 올해·내년 주소 > 받기, 404 연도는 건너뜀
 * 모든 연도가 404 아닌 이유로 실패하면 마지막 실패를 던짐, 같은 식별자 논문은 처음 것만
 */
@Slf4j
final class ConferenceYearPageFetcher {

    private static final int NOT_FOUND_STATUS = 404;

    private ConferenceYearPageFetcher() {
    }

    static List<ConferenceYearPage> fetchYearPages(FeedHttpClient feedHttpClient, String urlTemplate, Instant now) {
        List<ConferenceYearPage> yearPages = new ArrayList<>();
        CustomException lastFailure = null;
        boolean hasNotFoundYear = false;
        for (ConferenceYearUrl yearUrl : ConferenceYearUrls.expand(urlTemplate, now)) {
            try {
                yearPages.add(new ConferenceYearPage(yearUrl, feedHttpClient.fetch(yearUrl.url())));
            } catch (CustomException exception) {
                Integer httpStatus = FeedHttpClient.findHttpStatusInFailureMessage(exception.getMessage());
                if (httpStatus != null && httpStatus == NOT_FOUND_STATUS) {
                    // 아직 안 열린 연도 페이지
                    log.debug("[paper collect] conference page not found : year={}", yearUrl.year());
                    hasNotFoundYear = true;
                } else {
                    lastFailure = exception;
                }
            }
        }
        if (yearPages.isEmpty() && !hasNotFoundYear && lastFailure != null) {
            throw lastFailure;
        }
        if (lastFailure != null) {
            // 다른 연도는 받았거나 404 라 수집은 계속
            log.warn("[paper collect] conference page failed, other years kept : {}", lastFailure.getDetail());
        }
        return yearPages;
    }

    /** 연도별 논문 합치기 (같은 식별자는 앞 연도 것만) */
    static List<CollectedPaper> mergeByExternalId(Collection<List<CollectedPaper>> papersByYear) {
        Map<String, CollectedPaper> paperByExternalId = new LinkedHashMap<>();
        papersByYear.forEach(papers -> papers.forEach(paper -> paperByExternalId.putIfAbsent(paper.externalId(), paper)));
        return List.copyOf(paperByExternalId.values());
    }
}
