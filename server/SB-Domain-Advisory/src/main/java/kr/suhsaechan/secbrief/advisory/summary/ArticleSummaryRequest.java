package kr.suhsaechan.secbrief.advisory.summary;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;

/**
 * AI 요약 요청 1건: 제목, 지역, 종류, 작성 규칙의 글 종류, 요약 입력 (출처가 준 요약문·공개 설명, 기사 본문 페이지는 아님),
 * 원문 데이터의 사실 값 (검증에만 쓰고 모델에는 걸린 곳이 있을 때 걸린 글 조각으로만 감)
 */
public record ArticleSummaryRequest(String title, ArticleRegion region, ArticleKind kind, SummaryWritingKind writingKind,
                                    String sourceText, List<SourceFact> sourceFacts) {

    public ArticleSummaryRequest {
        sourceFacts = sourceFacts == null ? List.of() : List.copyOf(sourceFacts);
    }

    /** 사실 값이 없는 요청 */
    public ArticleSummaryRequest(String title, ArticleRegion region, ArticleKind kind, SummaryWritingKind writingKind,
                                 String sourceText) {
        this(title, region, kind, writingKind, sourceText, List.of());
    }
}
