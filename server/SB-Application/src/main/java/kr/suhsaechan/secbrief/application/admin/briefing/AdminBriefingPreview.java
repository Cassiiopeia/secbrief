package kr.suhsaechan.secbrief.application.admin.briefing;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.ArticleSummaryState;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;
import kr.suhsaechan.secbrief.advisory.summary.ArticleBrief;

/**
 * 브리핑 미리보기 1건: 기사(제목·번역 제목·출처·원문·시각), 요약 상태, 브리핑(없으면 null) 또는 이전 구조 요약, 원문 사실 값
 * 앱 상세와 같은 값을 읽음 (화면 모양은 관리자 화면 것)
 */
public record AdminBriefingPreview(
        long articleId,
        String title,
        // AI 번역 제목 (없거나 원문과 같으면 null)
        String translatedTitle,
        String sourceName,
        String originalUrl,
        Instant publishedAt,
        Instant collectedAt,
        AdminBriefingStatus status,
        int attemptCount,
        String failureReason,
        ArticleBrief brief,
        // 브리핑이 없을 때의 이전 구조 요약·핵심 정리 (없으면 null·빈 목록)
        String legacySummary,
        List<String> legacyKeyPoints,
        List<SourceFact> sourceFacts,
        boolean canResummarize
) {

    public static AdminBriefingPreview of(Article article) {
        ArticleSummaryState summaryState = article.getSummaryState();
        String translatedTitle = article.getAiAnalysisState().getTranslatedTitle();
        boolean hasBrief = summaryState.hasBrief();
        return new AdminBriefingPreview(article.getId(), article.getTitle(),
                translatedTitle == null || translatedTitle.equals(article.getTitle()) ? null : translatedTitle,
                article.getSource().getDisplayName(), article.getOriginalUrl(), article.getPublishedAt(),
                article.getCollectedAt(), AdminBriefingStatus.of(summaryState), summaryState.getAttemptCount(),
                summaryState.getFailureReason(), hasBrief ? summaryState.getBrief() : null,
                hasBrief ? null : summaryState.getSummary(), hasBrief ? List.of() : summaryState.getKeyPoints(),
                article.getSourceFacts(), article.canResummarize());
    }
}
