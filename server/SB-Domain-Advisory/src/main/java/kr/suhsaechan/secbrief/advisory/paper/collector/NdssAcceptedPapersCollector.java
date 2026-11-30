package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.collector.FeedHttpClient;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * NDSS 수집기: 올해·내년 채택 목록 ({yyyy} 틀) > 아직 없는 논문만 논문 페이지에서 초록 (1회 최대 40건, 1초 간격)
 * 이번에 논문 페이지를 읽은 논문만 돌려줌 (못 읽은 새 논문은 다음 수집에), 논문 페이지 실패는 초록 없이
 * 출처가 제목·링크만이면 논문 페이지를 열지 않고 새 논문 전부
 */
@Slf4j
@Component
public class NdssAcceptedPapersCollector implements PaperCollector {

    // 한 번 수집에 읽는 논문 페이지 수 상한
    static final int DEFAULT_MAXIMUM_PAPER_PAGE_COUNT = 40;
    // 논문 페이지 요청 사이 간격 (학회 사이트 부담 줄임)
    static final Duration DEFAULT_PAPER_PAGE_INTERVAL = Duration.ofSeconds(1);

    private final FeedHttpClient feedHttpClient;
    private final int maximumPaperPageCount;
    private final Duration paperPageInterval;

    @Autowired
    public NdssAcceptedPapersCollector(FeedHttpClient feedHttpClient) {
        this(feedHttpClient, DEFAULT_MAXIMUM_PAPER_PAGE_COUNT, DEFAULT_PAPER_PAGE_INTERVAL);
    }

    // 상한·간격을 정해 두는 테스트용
    NdssAcceptedPapersCollector(FeedHttpClient feedHttpClient, int maximumPaperPageCount, Duration paperPageInterval) {
        this.feedHttpClient = feedHttpClient;
        this.maximumPaperPageCount = maximumPaperPageCount;
        this.paperPageInterval = paperPageInterval;
    }

    @Override
    public FeedFormat supportedFeedFormat() {
        return FeedFormat.NDSS_ACCEPTED;
    }

    @Override
    public PaperCollectOutcome collect(PaperCollectRequest request) {
        List<CollectedPaper> listedPapers = ConferenceYearPageFetcher.mergeByExternalId(
                ConferenceYearPageFetcher.fetchYearPages(feedHttpClient, request.source().getFeedUrl(), request.now())
                        .stream()
                        .map(yearPage -> NdssAcceptedPapersParser.parse(yearPage.body(), yearPage.yearUrl()))
                        .toList());
        List<CollectedPaper> unknownPapers = listedPapers.stream()
                .filter(paper -> !request.isKnownExternalId().test(paper.externalId()))
                .toList();
        // 제목·링크만 출처 > 논문 페이지 요청 없이 새 논문 전부
        if (!request.source().toPaperAbstractUse().canFetchAbstract()) {
            return PaperCollectOutcome.ofPapers(unknownPapers);
        }
        List<CollectedPaper> newPapers = unknownPapers.stream().limit(maximumPaperPageCount).toList();
        // 새 논문마다 논문 페이지 > 초록 (요청 사이 간격)
        List<CollectedPaper> papersWithAbstract = new ArrayList<>(newPapers.size());
        for (int index = 0; index < newPapers.size(); index++) {
            // 중단 요청이면 읽은 데까지만
            if (index > 0 && !hasWaitedPaperPageInterval()) {
                break;
            }
            papersWithAbstract.add(newPapers.get(index).withAbstractText(fetchAbstractTextOrNull(newPapers.get(index))));
        }
        return PaperCollectOutcome.ofPapers(papersWithAbstract);
    }

    // 실패는 초록 없이 (전체 수집은 계속)
    private String fetchAbstractTextOrNull(CollectedPaper paper) {
        try {
            return NdssPaperPageParser.parseAbstractText(feedHttpClient.fetch(paper.landingUrl()), paper.landingUrl());
        } catch (CustomException exception) {
            log.debug("[paper collect] ndss paper page failed : id={}, cause={}", paper.externalId(), exception.getDetail());
            return null;
        }
    }

    private boolean hasWaitedPaperPageInterval() {
        if (paperPageInterval.isZero()) {
            return true;
        }
        try {
            Thread.sleep(paperPageInterval);
            return true;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
