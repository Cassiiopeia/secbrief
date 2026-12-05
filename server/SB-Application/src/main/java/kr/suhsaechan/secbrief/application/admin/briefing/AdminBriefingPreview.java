package kr.suhsaechan.secbrief.application.admin.briefing;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.ArticleSummaryState;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;
import kr.suhsaechan.secbrief.advisory.summary.ArticleBrief;
import kr.suhsaechan.secbrief.application.admin.briefing.quality.AdminBriefingQuality;

/**
 * 브리핑 미리보기 1건: 기사(제목·번역 제목·출처·원문·시각), 요약 상태, 브리핑(없으면 null) 또는 이전 구조 요약, 원문 사실 값,
 * 숨김 여부·품질 점검 결과 (#164). 앱 상세와 같은 값을 읽되 숨긴 브리핑도 보여 줌 (화면 모양은 관리자 화면 것)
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
        boolean canResummarize,
        // 관리자가 숨긴 브리핑 (앱은 원문 링크만)
        boolean isBriefHidden,
        // 지금 브리핑의 품질 점검 결과 (점검 전이면 null)
        AdminBriefingQuality quality
) {

    public static AdminBriefingPreview of(Article article, AdminBriefingQuality quality) {
        ArticleSummaryState summaryState = article.getSummaryState();
        String translatedTitle = article.getAiAnalysisState().getTranslatedTitle();
        boolean hasBrief = summaryState.hasStoredBrief();
        return new AdminBriefingPreview(article.getId(), article.getTitle(),
                translatedTitle == null || translatedTitle.equals(article.getTitle()) ? null : translatedTitle,
                article.getSource().getDisplayName(), article.getOriginalUrl(), article.getPublishedAt(),
                article.getCollectedAt(), AdminBriefingStatus.of(summaryState), summaryState.getAttemptCount(),
                summaryState.getFailureReason(), hasBrief ? article.getDisplayBrief() : null,
                hasBrief ? null : summaryState.getSummary(), hasBrief ? List.of() : summaryState.getKeyPoints(),
                article.getSourceFacts(), article.canResummarize(), summaryState.isBriefHidden(), quality);
    }
}
