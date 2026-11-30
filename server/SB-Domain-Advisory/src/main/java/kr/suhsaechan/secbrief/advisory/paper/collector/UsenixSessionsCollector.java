package kr.suhsaechan.secbrief.advisory.paper.collector;

import kr.suhsaechan.secbrief.advisory.collector.FeedHttpClient;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * USENIX Security 수집기: 올해·내년 발표 일정 페이지 ({yy} 틀) > 파싱 > 식별자로 합침
 * since 는 쓰지 않음 (페이지 전체, 중복은 저장 단계가 거름)
 */
@Component
@RequiredArgsConstructor
public class UsenixSessionsCollector implements PaperCollector {

    private final FeedHttpClient feedHttpClient;

    @Override
    public FeedFormat supportedFeedFormat() {
        return FeedFormat.USENIX_SESSIONS;
    }

    @Override
    public PaperCollectOutcome collect(PaperCollectRequest request) {
        return PaperCollectOutcome.ofPapers(ConferenceYearPageFetcher.mergeByExternalId(
                ConferenceYearPageFetcher.fetchYearPages(feedHttpClient, request.source().getFeedUrl(), request.now())
                        .stream()
                        .map(yearPage -> UsenixSessionsParser.parse(yearPage.body(), yearPage.yearUrl()))
                        .toList()));
    }
}
