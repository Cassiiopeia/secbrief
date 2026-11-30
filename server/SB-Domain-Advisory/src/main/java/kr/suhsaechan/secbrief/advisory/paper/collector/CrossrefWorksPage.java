package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.util.List;

/**
 * Crossref works 응답 1쪽: 학회 이름 거름 뒤 남은 논문, 받은 항목 수 (쪽 크기보다 적으면 마지막 쪽)
 */
public record CrossrefWorksPage(List<CollectedPaper> papers, int receivedItemCount) {

    public CrossrefWorksPage {
        papers = List.copyOf(papers);
    }
}
