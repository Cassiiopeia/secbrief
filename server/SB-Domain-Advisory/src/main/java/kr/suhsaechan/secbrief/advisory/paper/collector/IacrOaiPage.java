package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.util.List;

/**
 * IACR ePrint OAI-PMH 응답 1쪽: 논문, 다음 쪽 토큰 (없으면 null: 마지막 쪽)
 */
public record IacrOaiPage(List<CollectedPaper> papers, String resumptionToken) {

    public IacrOaiPage {
        papers = List.copyOf(papers);
    }

    public boolean hasNextPage() {
        return resumptionToken != null;
    }
}
