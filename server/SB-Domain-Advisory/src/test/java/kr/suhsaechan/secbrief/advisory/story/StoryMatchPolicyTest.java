package kr.suhsaechan.secbrief.advisory.story;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import org.junit.jupiter.api.Test;

/**
 * 같은 사건 판정 규칙: 제외 쌍, 같은 CVE(7일), 뉴스끼리 이름·유사도 기준, 묶음 제약, 대표 고르기
 */
class StoryMatchPolicyTest {

    private static final Instant PUBLISHED_AT = Instant.parse("2026-11-20T00:00:00Z");
    private static final StoryMatchThresholds THRESHOLDS = StoryMatchThresholds.defaults();

    @Test
    void sameCveWithinSevenDaysJoinsAnyKindButNotTwoVulnerabilityRecords() {
        StoryArticleSnapshot advisory = snapshot(1, ArticleKind.ADVISORY, SourceCode.KISA, 0, "", Set.of("CVE-2026-1"), null);
        StoryArticleSnapshot news = snapshot(2, ArticleKind.NEWS, SourceCode.DAILYSECU, 6, "", Set.of("CVE-2026-1"), null);
        StoryArticleSnapshot lateNews = snapshot(3, ArticleKind.NEWS, SourceCode.DAILYSECU, 8, "", Set.of("CVE-2026-1"), null);
        StoryArticleSnapshot nvd = snapshot(4, ArticleKind.VULNERABILITY, SourceCode.NVD, 0, "", Set.of("CVE-2026-1"), null);
        StoryArticleSnapshot ghsa = snapshot(5, ArticleKind.VULNERABILITY, SourceCode.GHSA, 0, "", Set.of("CVE-2026-1"), null);

        assertThat(StoryMatchPolicy.match(advisory, news, THRESHOLDS)).hasValueSatisfying(match -> {
            assertThat(match.isAuto()).isTrue();
            assertThat(match.reason()).isEqualTo(StoryMatchReason.SAME_CVE);
        });
        assertThat(StoryMatchPolicy.match(advisory, lateNews, THRESHOLDS)).isEmpty();
        assertThat(StoryMatchPolicy.match(nvd, ghsa, THRESHOLDS)).isEmpty();
        assertThat(StoryMatchPolicy.match(nvd, advisory, THRESHOLDS)).isPresent();
    }

    @Test
    void sameSourceAdvisoriesAndExcludedSourcesNeverJoin() {
        StoryArticleSnapshot firstRedHat = snapshot(1, ArticleKind.ADVISORY, SourceCode.REDHAT_RHSA, 0, "", Set.of("CVE-2026-2"), unit(1));
        StoryArticleSnapshot secondRedHat = snapshot(2, ArticleKind.ADVISORY, SourceCode.REDHAT_RHSA, 0, "", Set.of("CVE-2026-2"), unit(1));
        StoryArticleSnapshot alertLevel = snapshot(3, ArticleKind.ADVISORY, SourceCode.KISA_ALERT_LEVEL, 0, "", Set.of("CVE-2026-2"), unit(1));

        assertThat(StoryMatchPolicy.match(firstRedHat, secondRedHat, THRESHOLDS)).isEmpty();
        assertThat(StoryMatchPolicy.match(firstRedHat, alertLevel, THRESHOLDS)).isEmpty();
    }

    @Test
    void newsTitleRulesUseSubjectAndSimilarityThresholds() {
        StoryArticleSnapshot base = news(1, SourceCode.THE_HACKER_NEWS, "fortinet", 1.0);
        // 같은 이름 + 0.70 이상 > 바로 묶음, 0.65~0.70 > 후보, 그 아래 > 없음 (#324 하향: 판정한 164쌍 중 같은 이름 0.70 이상은 97% 같은 사건)
        assertThat(match(base, news(2, SourceCode.DAILYSECU, "fortinet", 0.83))).hasValueSatisfying(match -> {
            assertThat(match.level()).isEqualTo(StoryMatchLevel.AUTO);
            assertThat(match.reason()).isEqualTo(StoryMatchReason.SAME_SUBJECT);
        });
        assertThat(match(base, news(3, SourceCode.DAILYSECU, "fortinet", 0.727)))
                .hasValueSatisfying(match -> assertThat(match.level()).isEqualTo(StoryMatchLevel.AUTO));
        assertThat(match(base, news(9, SourceCode.DAILYSECU, "fortinet", 0.67)))
                .hasValueSatisfying(match -> assertThat(match.level()).isEqualTo(StoryMatchLevel.CANDIDATE));
        assertThat(match(base, news(10, SourceCode.DAILYSECU, "fortinet", 0.60))).isEmpty();
        // 이름 없이: 0.85 이상 바로 묶음, 0.80~0.85 는 후보
        assertThat(match(base, news(11, SourceCode.THE_HACKER_NEWS, "", 0.86)))
                .hasValueSatisfying(match -> assertThat(match.level()).isEqualTo(StoryMatchLevel.AUTO));
        assertThat(match(base, news(12, SourceCode.THE_HACKER_NEWS, "", 0.82)))
                .hasValueSatisfying(match -> assertThat(match.level()).isEqualTo(StoryMatchLevel.CANDIDATE));
        // 이름 없이: 다른 매체 0.75 이상 후보, 같은 매체는 0.80 부터
        assertThat(match(base, news(4, SourceCode.DAILYSECU, "", 0.77)))
                .hasValueSatisfying(match -> assertThat(match.reason()).isEqualTo(StoryMatchReason.SIMILAR_TITLE));
        assertThat(match(base, news(5, SourceCode.THE_HACKER_NEWS, "", 0.77))).isEmpty();
        assertThat(match(base, news(6, SourceCode.THE_HACKER_NEWS, "", 0.93)))
                .hasValueSatisfying(match -> assertThat(match.isAuto()).isTrue());
        // 이름이 달라도 카탈로그 제품이 같으면 같은 이름
        StoryArticleSnapshot productNews = new StoryArticleSnapshot(7, ArticleKind.NEWS, SourceCode.DAILYSECU, "데일리시큐",
                PUBLISHED_AT, "포티넷", "fortinet-fortiweb", "", Set.of(), unit(0.81));
        StoryArticleSnapshot sameProductNews = new StoryArticleSnapshot(8, ArticleKind.NEWS, SourceCode.THE_HACKER_NEWS, "THN",
                PUBLISHED_AT, "fortinet", "fortinet-fortiweb", "", Set.of(), unit(1));
        assertThat(match(productNews, sameProductNews)).hasValueSatisfying(match -> assertThat(match.isAuto()).isTrue());
    }

    @Test
    void titleRulesApplyOnlyToNewsWithinThreeDaysAndWithEmbeddings() {
        StoryArticleSnapshot base = news(1, SourceCode.THE_HACKER_NEWS, "fortinet", 1.0);
        StoryArticleSnapshot lateNews = snapshot(2, ArticleKind.NEWS, SourceCode.DAILYSECU, 4, "fortinet", Set.of(), unit(0.99));
        StoryArticleSnapshot advisory = snapshot(3, ArticleKind.ADVISORY, SourceCode.KISA, 0, "fortinet", Set.of(), unit(0.99));
        StoryArticleSnapshot withoutEmbedding = snapshot(4, ArticleKind.NEWS, SourceCode.DAILYSECU, 0, "fortinet", Set.of(), null);

        assertThat(match(base, lateNews)).isEmpty();
        assertThat(match(base, advisory)).isEmpty();
        assertThat(match(base, withoutEmbedding)).isEmpty();
    }

    @Test
    void storyLimitsSpanCountAndVulnerabilityRecords() {
        StoryArticleSnapshot vulnerability = snapshot(1, ArticleKind.VULNERABILITY, SourceCode.NVD, 2, "", Set.of(), null);
        StoryArticleSnapshot news = snapshot(2, ArticleKind.NEWS, SourceCode.DAILYSECU, 8, "", Set.of(), null);

        assertThat(StoryMatchPolicy.canJoinStory(vulnerability, PUBLISHED_AT, 2, 0)).isTrue();
        assertThat(StoryMatchPolicy.canJoinStory(vulnerability, PUBLISHED_AT, 2, 1)).isFalse();
        assertThat(StoryMatchPolicy.canJoinStory(news, PUBLISHED_AT, 2, 1)).isFalse();
        assertThat(StoryMatchPolicy.canJoinStory(vulnerability, PUBLISHED_AT, StoryMatchPolicy.MAXIMUM_STORY_ARTICLE_COUNT, 0))
                .isFalse();
    }

    @Test
    void leadPrefersAdvisoryThenBriefThenEarliest() {
        List<StoryLeadPolicy.StoryLeadCandidate> candidates = List.of(
                new StoryLeadPolicy.StoryLeadCandidate(1, ArticleKind.NEWS, true, PUBLISHED_AT),
                new StoryLeadPolicy.StoryLeadCandidate(2, ArticleKind.ADVISORY, false, PUBLISHED_AT.plusSeconds(60)),
                new StoryLeadPolicy.StoryLeadCandidate(3, ArticleKind.VULNERABILITY, true, PUBLISHED_AT));
        assertThat(StoryLeadPolicy.chooseLeadArticleId(candidates)).isEqualTo(2);

        List<StoryLeadPolicy.StoryLeadCandidate> newsCandidates = List.of(
                new StoryLeadPolicy.StoryLeadCandidate(4, ArticleKind.NEWS, false, PUBLISHED_AT),
                new StoryLeadPolicy.StoryLeadCandidate(5, ArticleKind.NEWS, true, PUBLISHED_AT.plusSeconds(60)),
                new StoryLeadPolicy.StoryLeadCandidate(6, ArticleKind.NEWS, true, PUBLISHED_AT.plusSeconds(120)));
        assertThat(StoryLeadPolicy.chooseLeadArticleId(newsCandidates)).isEqualTo(5);
    }

    @Test
    void differentInstallmentsOfSameSeriesNeverJoinEvenWithHighSimilarity() {
        // 무시한 실제 쌍 재현: 연재 번호만 다른 같은 틀 제목 (유사도 0.80~0.87)
        StoryArticleSnapshot tenth = seriesNews(1, "[2026 보안 이슈 결산-10] AI 안전·생체인식 확산, 기술 고도화 속 신뢰성 확보 과제");
        StoryArticleSnapshot eleventh = withSimilarity(
                seriesNews(2, "[2026 보안 이슈 결산-11] 클라우드·공급망 위협 증가, 보안 체계 재정비 필요"), 0.87);
        assertThat(match(tenth, eleventh)).isEmpty();
        // 시리즈 키워드만 있는 연작 (수상 기사)
        StoryArticleSnapshot awardFirst = seriesNews(3, "[시큐리티 어워드] A사, 올해의 제품상 수상");
        StoryArticleSnapshot awardSecond = withSimilarity(seriesNews(4, "[시큐리티 어워드] B사, 올해의 제품상 수상"), 0.86);
        assertThat(match(awardFirst, awardSecond)).isEmpty();
    }

    @Test
    void sameBodyTitleOrNonSeriesBracketStillJoins() {
        // 본문 제목이 같으면 같은 글 (접두어 표기만 다름)
        StoryArticleSnapshot first = seriesNews(1, "[2026 보안 이슈 결산-10] AI 안전 과제");
        StoryArticleSnapshot second = withSimilarity(seriesNews(2, "[2026 보안 이슈 결산-10] AI 안전 과제"), 0.95);
        assertThat(match(first, second)).hasValueSatisfying(match -> assertThat(match.isAuto()).isTrue());
        // [속보] 같은 일반 말머리는 연재가 아님
        StoryArticleSnapshot breaking = seriesNews(3, "[속보] 대형 증권사 해킹 피해");
        StoryArticleSnapshot breakingFollowUp = withSimilarity(seriesNews(4, "[속보] 증권사 해킹 피해 확대"), 0.90);
        assertThat(match(breaking, breakingFollowUp)).hasValueSatisfying(match -> assertThat(match.isAuto()).isTrue());
    }

    private static StoryArticleSnapshot seriesNews(long articleId, String title) {
        return new StoryArticleSnapshot(articleId, ArticleKind.NEWS, SourceCode.DAILYSECU, "데일리시큐", PUBLISHED_AT, "", null,
                title, Set.of(), unit(1.0));
    }

    private static StoryArticleSnapshot withSimilarity(StoryArticleSnapshot snapshot, double similarity) {
        return new StoryArticleSnapshot(snapshot.articleId(), snapshot.kind(), snapshot.sourceCode(), snapshot.publisherName(),
                snapshot.publishedAt(), snapshot.normalizedSubjectName(), snapshot.productCode(), snapshot.title(), snapshot.cveIds(),
                unit(similarity));
    }

    private static Optional<StoryMatch> match(StoryArticleSnapshot first, StoryArticleSnapshot second) {
        return StoryMatchPolicy.match(first, second, THRESHOLDS);
    }

    private static StoryArticleSnapshot news(long articleId, String sourceCode, String subjectName, double similarity) {
        return snapshot(articleId, ArticleKind.NEWS, sourceCode, 0, subjectName, Set.of(), unit(similarity));
    }

    private static StoryArticleSnapshot snapshot(long articleId, ArticleKind kind, String sourceCode, int publishedDaysLater,
                                                 String subjectName, Set<String> cveIds, float[] embedding) {
        return new StoryArticleSnapshot(articleId, kind, sourceCode, sourceCode, PUBLISHED_AT.plus(Duration.ofDays(publishedDaysLater)),
                subjectName, null, "", cveIds, embedding);
    }

    // 기준 벡터 (1, 0) 과의 코사인이 similarity 인 단위 벡터
    private static float[] unit(double similarity) {
        return new float[]{(float) similarity, (float) Math.sqrt(Math.max(0, 1 - similarity * similarity))};
    }
}
