package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.collector.FeedValidators;

/**
 * 논문 출처 1곳 수집 결과: 변경 없음 여부, 다음 수집에 쓸 검증값, 받은 논문, 마지막 응답 코드
 * 변경 없음이면 논문은 빈 목록
 */
public record PaperCollectOutcome(boolean isNotModified, FeedValidators feedValidators, List<CollectedPaper> papers) {

    public static PaperCollectOutcome ofPapers(List<CollectedPaper> papers) {
        return new PaperCollectOutcome(false, FeedValidators.NONE, List.copyOf(papers));
    }

    public static PaperCollectOutcome ofPapers(List<CollectedPaper> papers, FeedValidators feedValidators) {
        return new PaperCollectOutcome(false, feedValidators, List.copyOf(papers));
    }

    public static PaperCollectOutcome notModified(FeedValidators feedValidators) {
        return new PaperCollectOutcome(true, feedValidators, List.of());
    }
}
