package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * IEEE S&P 초록 다시 받기 (#221): 채택 목록에 초록이 없음 > arXiv 제목 완전 일치 논문의 초록만, 없으면 제목·링크 유지
 */
@Component
@RequiredArgsConstructor
public class IeeeSpPaperAbstractFetcher implements PaperAbstractFetcher {

    private final ArxivTitleAbstractFinder arxivTitleAbstractFinder;

    @Override
    public FeedFormat supportedFeedFormat() {
        return FeedFormat.IEEE_SP_ACCEPTED;
    }

    @Override
    public Optional<String> fetchAbstractText(PaperAbstractFetchTarget target) {
        return arxivTitleAbstractFinder.findAbstractTextByExactTitle(target.title());
    }
}
