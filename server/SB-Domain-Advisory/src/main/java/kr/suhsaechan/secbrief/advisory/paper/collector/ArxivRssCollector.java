package kr.suhsaechan.secbrief.advisory.paper.collector;

import kr.suhsaechan.secbrief.advisory.collector.FeedFetchResult;
import kr.suhsaechan.secbrief.advisory.collector.FeedHttpClient;
import kr.suhsaechan.secbrief.advisory.collector.FeedValidators;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * arXiv 분야 RSS 수집기: 조건부 내려받기 1회 > 변경 없으면 종료 > 파싱
 * arXiv 요청 간격 규칙(3초에 1회)을 지키려고 한 번만 부름, since 는 쓰지 않음 (피드가 하루치)
 */
@Component
@RequiredArgsConstructor
public class ArxivRssCollector implements PaperCollector {

    private final FeedHttpClient feedHttpClient;

    @Override
    public FeedFormat supportedFeedFormat() {
        return FeedFormat.ARXIV_RSS;
    }

    @Override
    public PaperCollectOutcome collect(PaperCollectRequest request) {
        FeedFetchResult fetchResult = feedHttpClient.fetchIfChanged(
                request.source().getFeedUrl(), FeedValidators.of(request.source()));
        if (fetchResult.isNotModified()) {
            return PaperCollectOutcome.notModified(fetchResult.validators());
        }
        return PaperCollectOutcome.ofPapers(ArxivRssParser.parse(fetchResult.body()), fetchResult.validators());
    }
}
