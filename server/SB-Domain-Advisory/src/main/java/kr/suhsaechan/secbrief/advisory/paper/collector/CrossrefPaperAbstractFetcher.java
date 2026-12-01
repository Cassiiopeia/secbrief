package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Crossref 출처 초록 다시 받기 (#221, ACM CCS): DOI 의 Crossref abstract > 없으면 arXiv 제목 완전 일치 초록
 * dl.acm.org 는 자동 요청을 막아(403) 받지 않음, 초록 사용 범위 판정은 호출부(출처 값)가 함
 */
@Component
@RequiredArgsConstructor
public class CrossrefPaperAbstractFetcher implements PaperAbstractFetcher {

    private final CrossrefCollector crossrefCollector;
    private final ArxivTitleAbstractFinder arxivTitleAbstractFinder;

    @Override
    public FeedFormat supportedFeedFormat() {
        return FeedFormat.CROSSREF_API;
    }

    @Override
    public Optional<String> fetchAbstractText(PaperAbstractFetchTarget target) {
        Optional<String> crossrefAbstractText = target.doi() == null
                ? Optional.empty()
                : crossrefCollector.fetchWorkAbstractText(target.doi());
        return crossrefAbstractText.isPresent()
                ? crossrefAbstractText
                : arxivTitleAbstractFinder.findAbstractTextByExactTitle(target.title());
    }
}
