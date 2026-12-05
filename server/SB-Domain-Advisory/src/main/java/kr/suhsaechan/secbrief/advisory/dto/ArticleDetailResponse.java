package kr.suhsaechan.secbrief.advisory.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.summary.ArticleBrief;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummary;
import kr.suhsaechan.secbrief.advisory.change.ArticleChange;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.ArticleSummaryState;
import kr.suhsaechan.secbrief.advisory.summary.SummaryPendingReason;

/**
 * 기사 상세(브리프) 응답: 기사 + AI 브리핑 + 이전 구조(요약·핵심 정리·대응 안내) + 원문에 있는 사실 값 + 관련 기사
 * 브리핑이 있는 기사: brief + 이전 구조 3개(브리핑에서 옮긴 값, 이전 앱 빌드용), 이전 요약만 있는 기사: brief null + 이전 구조 3개
 * 요약이 없으면(입력 없음·대기·실패) brief·summary null, keyPoints 빈 목록, isAiSummarized false: 화면은 제목·사실 값·원문 링크로 열림
 * 원문 변경(#153)은 changes·isBriefRefreshPending·epss, 대응 모아보기(#71)는 responseGuideSections (빈 구역은 빼고 화면 순서대로), relatedItems 는 이전 앱 빌드·모아보기가 빌 때를 위해 계속 채움
 * 같은 사건 보도(#163)는 storyArticles (대표 먼저 > 최신순, 자기 자신 제외, 묶음 없으면 빈 목록)
 * 좋아요 수(#127)·보는 계정의 반응(#240, 로그아웃이면 null)은 회원 도메인 값이라 웹 계층이 withReactions 로 채움
 */
public record ArticleDetailResponse(
        ArticleResponse article,
        // 브리핑 구조의 글 (없으면 null)
        ArticleBriefResponse brief,
        // 이전 구조 3개: 이전 앱 빌드가 읽음
        String summary,
        List<String> keyPoints,
        // 대응 안내: 입력에 적힌 조치만 (없으면 null)
        String actionGuide,
        // boolean 은 is 접두사 그대로 JSON 이름으로 (앱 모델과 같은 이름)
        @JsonProperty("isAiSummarized") boolean isAiSummarized,
        // 요약 대기만 true (입력 없음·실패·완료는 false, #87). 이전 앱 빌드는 모르는 값이라 무시
        @JsonProperty("isSummaryPending") boolean isSummaryPending,
        // 대기 중 쉬는 사유 (#252): DAILY_LIMIT(오늘 요약 상한), AI_BUDGET(AI 예산 소진), 곧 요약하거나 대기가 아니면 null
        SummaryPendingReason summaryPendingReason,
        List<SourceFactResponse> facts,
        List<ArticleResponse> relatedItems,
        // 공식 대응 > 확인된 정보 > 관련 기사 (찾은 것이 없으면 빈 목록)
        List<ResponseGuideSectionResponse> responseGuideSections,
        // 원문 변경 (#153): 최근순 (첫 채우기 제외, 없으면 빈 목록)
        List<ArticleChangeResponse> changes,
        // 원문이 바뀌어 브리핑을 다시 쓰려고 기다리는 중 (지금 brief 는 바뀌기 전 원문 기준)
        @JsonProperty("isBriefRefreshPending") boolean isBriefRefreshPending,
        // FIRST EPSS (없으면 null)
        ArticleEpssResponse epss,
        List<StoryArticleResponse> storyArticles,
        // 좋아요 수 (0 이상, 누가 눌렀는지는 없음)
        long likeCount,
        // 로그인한 계정의 저장·좋아요·관심 상태 (로그아웃·계정 없음은 null)
        ArticleViewerResponse viewer
) {

    /** 원문 변경 없이 (이전 호출부·테스트용) */
    public static ArticleDetailResponse of(Article article, List<Article> relatedArticles,
                                           List<ResponseGuideSectionResponse> responseGuideSections) {
        return of(article, relatedArticles, responseGuideSections, List.of());
    }

    /** 같은 사건 묶음 없이 (이전 호출부·테스트용) */
    public static ArticleDetailResponse of(Article article, List<Article> relatedArticles,
                                           List<ResponseGuideSectionResponse> responseGuideSections,
                                           List<ArticleChange> changes) {
        return of(article, null, relatedArticles, responseGuideSections, changes, List.of());
    }

    /** 대기 사유 없이 (이전 호출부·테스트용) */
    public static ArticleDetailResponse of(Article article, ArticleStorySummaryResponse storySummary,
                                           List<Article> relatedArticles,
                                           List<ResponseGuideSectionResponse> responseGuideSections,
                                           List<ArticleChange> changes, List<StoryArticleResponse> storyArticles) {
        return of(article, storySummary, relatedArticles, responseGuideSections, changes, storyArticles, null);
    }

    /** summaryPendingReason: 대기 기사의 쉬는 사유 (대기가 아니면 넘겨도 null 로 냄) */
    public static ArticleDetailResponse of(Article article, ArticleStorySummaryResponse storySummary,
                                           List<Article> relatedArticles,
                                           List<ResponseGuideSectionResponse> responseGuideSections,
                                           List<ArticleChange> changes, List<StoryArticleResponse> storyArticles,
                                           SummaryPendingReason summaryPendingReason) {
        ArticleSummaryState summaryState = article.getSummaryState();
        boolean isAiSummarized = summaryState.isSummarized();
        // 브리핑이 있으면 영향 대상·대응(이전 구조 필드 포함)은 사실 값으로 만든 글
        ArticleBrief displayBrief = summaryState.hasBrief() ? article.getDisplayBrief() : null;
        ArticleSummary displaySummary = displayBrief == null ? null : displayBrief.toLegacySummary();
        return new ArticleDetailResponse(
                ArticleResponse.from(article).withStory(storySummary),
                displayBrief == null ? null : ArticleBriefResponse.from(displayBrief),
                isAiSummarized ? summaryState.getSummary() : null,
                !isAiSummarized ? List.of() : displaySummary != null ? displaySummary.keyPoints() : summaryState.getKeyPoints(),
                !isAiSummarized ? null : displaySummary != null ? displaySummary.actionGuide() : summaryState.getActionGuide(),
                isAiSummarized,
                summaryState.isPending(),
                summaryState.isPending() ? summaryPendingReason : null,
                article.getSourceFacts().stream().map(SourceFactResponse::from).toList(),
                relatedArticles.stream().map(ArticleResponse::from).toList(),
                responseGuideSections,
                changes.stream().map(ArticleChangeResponse::from).toList(),
                summaryState.isRefreshPending(),
                ArticleEpssResponse.fromOrNull(article.getEpssState()),
                storyArticles,
                0,
                null);
    }

    /** 반응 값(좋아요 수, 보는 계정 상태)만 채운 사본 */
    public ArticleDetailResponse withReactions(long likeCount, ArticleViewerResponse viewer) {
        return new ArticleDetailResponse(article, brief, summary, keyPoints, actionGuide, isAiSummarized, isSummaryPending,
                summaryPendingReason, facts, relatedItems, responseGuideSections, changes, isBriefRefreshPending, epss,
                storyArticles, likeCount, viewer);
    }
}
