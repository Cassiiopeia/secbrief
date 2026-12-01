package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.collector.FeedHttpClient;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * NDSS 초록 다시 받기 (#221): 논문 페이지(공식 출판처 링크) > .paper-data 초록 (수집기와 같은 파서)
 */
@Component
@RequiredArgsConstructor
public class NdssPaperAbstractFetcher implements PaperAbstractFetcher {

    private final FeedHttpClient feedHttpClient;

    @Override
    public FeedFormat supportedFeedFormat() {
        return FeedFormat.NDSS_ACCEPTED;
    }

    @Override
    public Optional<String> fetchAbstractText(PaperAbstractFetchTarget target) {
        return Optional.ofNullable(NdssPaperPageParser.parseAbstractText(feedHttpClient.fetch(target.landingUrl()),
                target.landingUrl()));
    }
}
