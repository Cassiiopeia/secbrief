package kr.suhsaechan.secbrief.advisory.ai;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.constant.ArticleImportance;

/**
 * AI 분석 결과 (검증 전 값): 주제 code, 한국어 제목, 중요도, 제목 속 이름, 키워드, 분야 code, 맞는 게 없을 때의 새 주제·분야 이름 (없으면 null)
 * 저장 단계에서 ArticleTitleAnalysisPolicy·CatalogNameResolver 가 거름
 */
public record ArticleTitleAnalysis(String topicCode, String translatedTitle,
                                   ArticleImportance importance, String subjectName, List<String> keywords,
                                   String fieldCode, String newTopicName, String newFieldName) {

    /**
     * 새 이름 없는 결과
     */
    public ArticleTitleAnalysis(String topicCode, String translatedTitle, ArticleImportance importance,
                                String subjectName, List<String> keywords, String fieldCode) {
        this(topicCode, translatedTitle, importance, subjectName, keywords, fieldCode, null, null);
    }

    /**
     * 분야 없는 결과
     */
    public ArticleTitleAnalysis(String topicCode, String translatedTitle,
                                ArticleImportance importance, String subjectName, List<String> keywords) {
        this(topicCode, translatedTitle, importance, subjectName, keywords, null, null, null);
    }

    /**
     * 키워드 없는 결과
     */
    public ArticleTitleAnalysis(String topicCode, String translatedTitle,
                                ArticleImportance importance, String subjectName) {
        this(topicCode, translatedTitle, importance, subjectName, List.of(), null, null, null);
    }

    /**
     * 번역 제목만 바꾼 결과 (번역 고쳐 쓰기 반영)
     */
    public ArticleTitleAnalysis withTranslatedTitle(String repairedTranslatedTitle) {
        return new ArticleTitleAnalysis(topicCode, repairedTranslatedTitle, importance, subjectName, keywords, fieldCode,
                newTopicName, newFieldName);
    }
}
