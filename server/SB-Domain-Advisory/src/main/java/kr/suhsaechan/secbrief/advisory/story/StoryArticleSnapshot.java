package kr.suhsaechan.secbrief.advisory.story;

import java.time.Instant;
import java.util.Set;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;

/**
 * 묶기 판정에 쓰는 기사 1건의 값: 종류·출처·게시자·게시일, 비교 이름(정리한 제목 속 이름), 카탈로그 제품, 제목, CVE ID, 정규화 임베딩(없으면 null)
 */
public record StoryArticleSnapshot(
        long articleId,
        ArticleKind kind,
        String sourceCode,
        String publisherName,
        Instant publishedAt,
        // CatalogNameNormalizer 로 정리한 제목 속 이름 (없으면 빈 글자)
        String normalizedSubjectName,
        // 카탈로그 제품 code (없으면 null)
        String productCode,
        // 시리즈 접두어 판정용 원문 제목
        String title,
        Set<String> cveIds,
        float[] normalizedEmbedding
) {

    public boolean hasEmbedding() {
        return normalizedEmbedding != null;
    }
}
