package kr.suhsaechan.secbrief.advisory.story;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.embedding.EmbeddingVectors;

/**
 * 같은 사건 판정 (순수 함수): 두 기사 > 바로 묶음(AUTO) / 후보(CANDIDATE) / 없음
 * 규칙 7개 (먼저 맞는 것): 제외 쌍 > 같은 CVE(7일) > 뉴스끼리만(3일, 같은 연재 다른 회차 제외) > 같은 이름 + 높은 유사도 > 아주 높은 유사도 > 같은 이름 + 중간 유사도 > 높은 유사도(다른 매체는 조금 낮게)
 */
public final class StoryMatchPolicy {

    // 같은 CVE 로 묶는 게시일 차이
    public static final Duration SAME_CVE_WINDOW = Duration.ofDays(7);
    // 이름·제목으로 묶는 게시일 차이 (뉴스 후속 보도는 대개 사흘 안)
    public static final Duration NEWS_WINDOW = Duration.ofDays(3);
    // 묶음 첫 게시일부터 이 기간 안의 기사만 합류 (사건이 길게 이어 붙지 않게)
    public static final Duration STORY_SPAN = Duration.ofDays(7);
    // 묶음 최대 기사 수
    public static final int MAXIMUM_STORY_ARTICLE_COUNT = 30;
    // 묶음에 들어가는 취약점 기록 수 상한 (여러 CVE 공지를 통해 다른 CVE 기록끼리 이어지지 않게)
    public static final int MAXIMUM_VULNERABILITY_RECORD_COUNT = 1;
    // 묶지 않는 출처 2개: 경보단계 글(사건이 아니라 단계 공지), 보고서(정기 간행물)
    public static final Set<String> EXCLUDED_SOURCE_CODES = Set.of(SourceCode.KISA_ALERT_LEVEL, SourceCode.KISA_REPORT);
    // CVE 일치 점수
    static final double SAME_CVE_SCORE = 1.0;

    private StoryMatchPolicy() {
    }

    /** 두 기사 비교 (순서 무관) */
    public static Optional<StoryMatch> match(StoryArticleSnapshot first, StoryArticleSnapshot second,
                                             StoryMatchThresholds thresholds) {
        if (isExcludedPair(first, second)) {
            return Optional.empty();
        }
        Duration publishedGap = Duration.between(first.publishedAt(), second.publishedAt()).abs();
        if (hasSharedCve(first, second) && publishedGap.compareTo(SAME_CVE_WINDOW) <= 0) {
            return Optional.of(new StoryMatch(StoryMatchLevel.AUTO, StoryMatchReason.SAME_CVE, SAME_CVE_SCORE));
        }
        // 공지·취약점 기록은 CVE 로만 (제품 이름만 같은 다른 결함이 많음)
        if (first.kind() != ArticleKind.NEWS || second.kind() != ArticleKind.NEWS
                || publishedGap.compareTo(NEWS_WINDOW) > 0
                || !first.hasEmbedding() || !second.hasEmbedding()
                || first.normalizedEmbedding().length != second.normalizedEmbedding().length) {
            return Optional.empty();
        }
        // 같은 연재의 다른 회차는 제목 틀이 같아 유사도가 높아도 다른 글 (#324)
        if (StorySeriesTitle.isDifferentArticleOfSameSeries(first.title(), second.title())) {
            return Optional.empty();
        }
        double similarity = EmbeddingVectors.toDotProduct(first.normalizedEmbedding(), second.normalizedEmbedding());
        return toTitleMatch(similarity, isSameSubject(first, second), isSamePublisher(first, second), thresholds);
    }

    /** 묶음이 이 기사를 더 받을 수 있는지: 기간·건수·취약점 기록 1건 제약 */
    public static boolean canJoinStory(StoryArticleSnapshot article, Instant storyFirstPublishedAt,
                                       int storyArticleCount, int storyVulnerabilityRecordCount) {
        if (storyArticleCount >= MAXIMUM_STORY_ARTICLE_COUNT) {
            return false;
        }
        if (article.kind() == ArticleKind.VULNERABILITY && storyVulnerabilityRecordCount >= MAXIMUM_VULNERABILITY_RECORD_COUNT) {
            return false;
        }
        return Duration.between(storyFirstPublishedAt, article.publishedAt()).abs().compareTo(STORY_SPAN) <= 0;
    }

    /** 묶기 대상 출처인지 (경보단계·보고서 제외) */
    public static boolean isClusterableSource(String sourceCode) {
        return !EXCLUDED_SOURCE_CODES.contains(sourceCode);
    }

    private static Optional<StoryMatch> toTitleMatch(double similarity, boolean isSameSubject, boolean isSamePublisher,
                                                     StoryMatchThresholds thresholds) {
        if (isSameSubject && similarity >= thresholds.autoSameSubjectSimilarity()) {
            return Optional.of(new StoryMatch(StoryMatchLevel.AUTO, StoryMatchReason.SAME_SUBJECT, similarity));
        }
        if (similarity >= thresholds.autoSimilarity()) {
            return Optional.of(new StoryMatch(StoryMatchLevel.AUTO, StoryMatchReason.SIMILAR_TITLE, similarity));
        }
        if (isSameSubject && similarity >= thresholds.candidateSameSubjectSimilarity()) {
            return Optional.of(new StoryMatch(StoryMatchLevel.CANDIDATE, StoryMatchReason.SAME_SUBJECT, similarity));
        }
        double candidateSimilarity = isSamePublisher
                ? thresholds.candidateSimilarity()
                : Math.min(thresholds.candidateSimilarity(), thresholds.candidateOtherPublisherSimilarity());
        if (similarity >= candidateSimilarity) {
            return Optional.of(new StoryMatch(StoryMatchLevel.CANDIDATE, StoryMatchReason.SIMILAR_TITLE, similarity));
        }
        return Optional.empty();
    }

    // 제외 쌍 3개: 같은 기사, 취약점 기록끼리(이미 CVE 로 병합, 다른 행은 다른 결함), 같은 출처 공지끼리(서로 다른 공지), 묶지 않는 출처
    private static boolean isExcludedPair(StoryArticleSnapshot first, StoryArticleSnapshot second) {
        if (first.articleId() == second.articleId()
                || !isClusterableSource(first.sourceCode()) || !isClusterableSource(second.sourceCode())) {
            return true;
        }
        if (first.kind() == ArticleKind.VULNERABILITY && second.kind() == ArticleKind.VULNERABILITY) {
            return true;
        }
        return first.kind() == ArticleKind.ADVISORY && second.kind() == ArticleKind.ADVISORY
                && Objects.equals(first.sourceCode(), second.sourceCode());
    }

    private static boolean hasSharedCve(StoryArticleSnapshot first, StoryArticleSnapshot second) {
        return first.cveIds().stream().anyMatch(second.cveIds()::contains);
    }

    // 같은 이름: 정리한 제목 속 이름이 같음 또는 카탈로그 제품 code 가 같음
    private static boolean isSameSubject(StoryArticleSnapshot first, StoryArticleSnapshot second) {
        boolean isSameSubjectName = !first.normalizedSubjectName().isEmpty()
                && first.normalizedSubjectName().equals(second.normalizedSubjectName());
        boolean isSameProduct = first.productCode() != null && first.productCode().equals(second.productCode());
        return isSameSubjectName || isSameProduct;
    }

    private static boolean isSamePublisher(StoryArticleSnapshot first, StoryArticleSnapshot second) {
        return Objects.equals(first.sourceCode(), second.sourceCode());
    }
}
