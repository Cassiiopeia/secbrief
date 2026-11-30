package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.util.List;

/**
 * KCI 논문 목록 응답 1쪽: 전체 건수, 논문 (등록일 거름 전)
 */
public record KciArticlePage(int totalCount, List<CollectedPaper> papers) {

    public KciArticlePage {
        papers = List.copyOf(papers);
    }
}
