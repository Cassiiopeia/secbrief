package kr.suhsaechan.secbrief.web.advisory;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.ArticleTopic;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.policy.ArticleDraft;
import kr.suhsaechan.secbrief.advisory.policy.RelatedArticlePolicy;
import kr.suhsaechan.secbrief.advisory.policy.ResponseGuidePolicy;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.ResponseGuideCandidate;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관련 기사·대응 모아보기 다시 쓴 SQL <-> 이전 SQL 결과 같음 (#136): 고정 난수 기사 80건(CVE 표기·이름 변형·키워드·주제·출처·게시일)을 모두 보는 기사로 비교
 * 흔한 키워드 기준(최소 20건) 아래 fixture, 주제 채우기 제외 주제는 이전 SQL 에 GENERAL 로 넘김
 */
@SpringBootTest
@ActiveProfiles("test")
// 기사의 출처(지연 로딩)를 읽으려고 테스트마다 트랜잭션 (끝나면 되돌림)
@Transactional
class RelatedArticleQueryEquivalenceTest extends PostgresContainerTestSupport {

    private static final int FIXTURE_ARTICLE_COUNT = 80;
    private static final long FIXTURE_SEED = 136L;
    private static final List<String> TITLE_CVE_IDS = List.of("CVE-2026-1111", "cve-2026-1111", "CVE-2026-11112", "CVE-2026-2222",
            "CVE-2025-33333", "CVE-2026-12345678", "xCVE-2026-2222y", "CVE-2024-4444");
    private static final List<String> SUBJECT_NAMES = List.of("Example VPN", "example-vpn", "EXAMPLE VPN", "Example", "Fortinet",
            "Fortinet FortiOS", "dnsdist", "F5");
    private static final List<String> KEYWORDS = List.of("dnsdist", "랜섬웨어", "VPN", "vpn", "원격 코드 실행", "FortiOS");
    private static final List<String> TOPICS = List.of("VULNERABILITY", "RANSOMWARE", "GENERAL", "PRIVACY", "EVENT", "REMOTE_ACCESS");
    private static final List<String> SOURCE_CODES = List.of(SourceCode.THE_HACKER_NEWS, SourceCode.KISA, SourceCode.NVD,
            SourceCode.DEBIAN_DSA, SourceCode.KISA_ALERT_LEVEL);

    // 이전 관련 기사 SQL (V0.10.5 이전 ArticleRepository.findRelatedArticleIds 그대로)
    private static final String LEGACY_RELATED_SQL = """
            select ranked.id
              from (select a.id, a.published_at,
                           coalesce(shared.shared_keyword_count, 0) as shared_keyword_count,
                           case when ? <> '' and (a.cve_id ~* ? or a.title ~* ?) then 0
                                when ? <> '' and lower(a.subject_name) = lower(?) then 1
                                when shared.shared_keyword_count is not null then 2
                                when ? <> 'GENERAL' and a.topic = ? then 3
                            end as match_rank
                      from article a
                      left join (select other.article_id, count(*) as shared_keyword_count
                                   from article_keyword mine
                                   join article_keyword other on other.keyword = mine.keyword
                                  where mine.article_id = ? and other.article_id <> ?
                                  group by other.article_id) shared on shared.article_id = a.id
                     where a.id <> ? and a.published_at >= ?) ranked
             where ranked.match_rank is not null
             order by ranked.match_rank, ranked.shared_keyword_count desc, ranked.published_at desc, ranked.id desc
             limit ?
            """;
    // 이전 대응 모아보기 SQL (V0.10.5 이전 그대로, excludedTopics 는 ResponseGuidePolicy 값 3개를 풀어 씀)
    private static final String LEGACY_RESPONSE_GUIDE_SQL = """
            select ranked.id as article_id, ranked.match_rank
              from (select a.id, a.is_kev, a.cvss_score, a.published_at,
                           case when ? <> '' and a.published_at >= ?
                                     and (a.cve_id ~* ? or a.title ~* ?) then 0
                                when viewed.name = '' or names.name is null or names.name = ''
                                     or a.topic in ('EVENT', 'POLICY', 'PRIVACY')
                                     or a.published_at < ? or a.published_at > ? then null
                                when s.code <> ? and not ? and names.name = viewed.name then 1
                                when s.code = ? and (viewed.name = names.name or viewed.name like names.name || ' %') then 2
                                when ? and (names.name = viewed.name or names.name like viewed.name || ' %') then 2
                            end as match_rank
                      from article a
                      join source s on s.id = a.source_id
                      cross join (select btrim(regexp_replace(lower(?), '[[:space:][:punct:]]+', ' ', 'g')) as name) viewed
                      cross join lateral (select btrim(regexp_replace(lower(a.subject_name), '[[:space:][:punct:]]+', ' ', 'g')) as name) names
                     where a.id <> ?) ranked
             where ranked.match_rank is not null
             order by ranked.match_rank, ranked.is_kev desc, ranked.cvss_score desc nulls last, ranked.published_at desc, ranked.id desc
             limit ?
            """;

    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final Instant now = Instant.now();

    @BeforeEach
    void saveFixtureArticles() {
        articleRepository.deleteAll();
        Random random = new Random(FIXTURE_SEED);
        for (int index = 0; index < FIXTURE_ARTICLE_COUNT; index++) {
            saveFixtureArticle(index, random);
        }
    }

    @Test
    void relatedArticleIdsMatchLegacyQueryForEveryArticle() {
        int comparedRelatedCount = 0;
        for (Article viewed : articleRepository.findAll()) {
            String subjectName = viewed.getAiAnalysisState().getSubjectName() == null ? "" : viewed.getAiAnalysisState().getSubjectName();
            String topicFillTopic = RelatedArticlePolicy.toTopicFillTopic(viewed.getAiAnalysisState().getTopic());
            Instant since = now.minus(RelatedArticlePolicy.RELATED_ARTICLE_LOOKBACK);

            List<Long> rewrittenIds = articleRepository.findRelatedArticleIds(viewed.getId(),
                    RelatedArticlePolicy.toCveIdList(viewed.getCveId(), viewed.getTitle()), subjectName, topicFillTopic, since,
                    RelatedArticlePolicy.GENERIC_KEYWORD_ARTICLE_RATIO, RelatedArticlePolicy.GENERIC_KEYWORD_MINIMUM_ARTICLE_COUNT,
                    RelatedArticlePolicy.MAXIMUM_RELATED_ARTICLE_COUNT);
            List<Long> legacyIds = findLegacyRelatedIds(viewed, subjectName,
                    topicFillTopic.isEmpty() ? ArticleTopic.GENERAL.name() : topicFillTopic, since);

            assertThat(rewrittenIds).as("viewed article %d", viewed.getId()).isEqualTo(legacyIds);
            comparedRelatedCount += legacyIds.size();
        }
        // 비교가 빈 목록끼리만 되지 않게 (fixture 가 실제로 묶이는지)
        assertThat(comparedRelatedCount).isGreaterThan(FIXTURE_ARTICLE_COUNT);
    }

    @Test
    void responseGuideCandidatesMatchLegacyQueryForEveryArticle() {
        int comparedCandidateCount = 0;
        for (Article viewed : articleRepository.findAll()) {
            boolean isViewedVendorNotice = ResponseGuidePolicy.isVendorNoticeSource(viewed.getSource().getCode());
            String productName = ResponseGuidePolicy.toProductMatchName(viewed);
            Instant cveSince = viewed.getPublishedAt().minus(ResponseGuidePolicy.CVE_MATCH_LOOKBACK);
            Instant productFrom = viewed.getPublishedAt().minus(ResponseGuidePolicy.PRODUCT_MATCH_WINDOW);
            Instant productTo = viewed.getPublishedAt().plus(ResponseGuidePolicy.PRODUCT_MATCH_WINDOW);

            List<String> rewrittenCandidates = articleRepository.findResponseGuideCandidates(viewed.getId(),
                            RelatedArticlePolicy.toCveIdList(viewed.getCveId(), viewed.getTitle()), cveSince, productName,
                            productFrom, productTo,
                            ResponseGuidePolicy.PRODUCT_MATCH_EXCLUDED_TOPICS.stream().map(ArticleTopic::name).toList(),
                            ResponseGuidePolicy.VENDOR_NOTICE_SOURCE_CODE, isViewedVendorNotice,
                            ResponseGuidePolicy.MAXIMUM_CANDIDATE_COUNT).stream()
                    .map(RelatedArticleQueryEquivalenceTest::toCandidateText)
                    .toList();
            String legacyCveIdPattern = toLegacyCveIdPattern(viewed);
            List<String> legacyCandidates = jdbcTemplate.query(LEGACY_RESPONSE_GUIDE_SQL,
                    (resultSet, rowNumber) -> resultSet.getLong("article_id") + ":" + resultSet.getInt("match_rank"),
                    legacyCveIdPattern, Timestamp.from(cveSince), legacyCveIdPattern, legacyCveIdPattern,
                    Timestamp.from(productFrom), Timestamp.from(productTo),
                    ResponseGuidePolicy.VENDOR_NOTICE_SOURCE_CODE, isViewedVendorNotice, ResponseGuidePolicy.VENDOR_NOTICE_SOURCE_CODE,
                    isViewedVendorNotice, productName, viewed.getId(), ResponseGuidePolicy.MAXIMUM_CANDIDATE_COUNT);

            assertThat(rewrittenCandidates).as("viewed article %d", viewed.getId()).isEqualTo(legacyCandidates);
            comparedCandidateCount += legacyCandidates.size();
        }
        assertThat(comparedCandidateCount).isGreaterThan(FIXTURE_ARTICLE_COUNT);
    }

    @Test
    void articleCveFollowsTitleAndCveIdChanges() {
        Article article = articleRepository.findAll().get(0);
        jdbcTemplate.update("update article set title = ?, cve_id = ? where id = ?",
                "Patch for cve-2026-7777 and CVE-2026-88888888", "CVE-2026-9999", article.getId());

        // 소문자 > 대문자, 8자리 번호는 뺌
        assertThat(jdbcTemplate.queryForList("select cve_id from article_cve where article_id = ? order by cve_id",
                String.class, article.getId())).containsExactly("CVE-2026-7777", "CVE-2026-9999");
    }

    private List<Long> findLegacyRelatedIds(Article viewed, String subjectName, String legacyTopic, Instant since) {
        String legacyCveIdPattern = toLegacyCveIdPattern(viewed);
        return jdbcTemplate.queryForList(LEGACY_RELATED_SQL, Long.class,
                legacyCveIdPattern, legacyCveIdPattern, legacyCveIdPattern, subjectName, subjectName, legacyTopic, legacyTopic,
                viewed.getId(), viewed.getId(), viewed.getId(), Timestamp.from(since),
                RelatedArticlePolicy.MAXIMUM_RELATED_ARTICLE_COUNT);
    }

    // 이전 RelatedArticlePolicy.toCveIdPattern: (CVE-1|CVE-2)(?!\d), CVE 가 없으면 빈 문자열
    private static String toLegacyCveIdPattern(Article viewed) {
        List<String> cveIds = RelatedArticlePolicy.findCveIds(viewed.getCveId(), viewed.getTitle());
        return cveIds.isEmpty() ? "" : "(" + String.join("|", cveIds) + ")(?!\\d)";
    }

    private static String toCandidateText(ResponseGuideCandidate candidate) {
        return candidate.getArticleId() + ":" + candidate.getMatchRank();
    }

    // 기사 1건: 출처·제목(CVE 0~2개)·게시일 무작위 > 이름·주제·KEV·CVSS·cve_id 열 직접 채움 (트리거가 article_cve 갱신) > 키워드
    private void saveFixtureArticle(int index, Random random) {
        Source source = sourceRepository.findByCode(SOURCE_CODES.get(random.nextInt(SOURCE_CODES.size()))).orElseThrow();
        List<String> titleParts = new ArrayList<>(List.of("Fixture " + index));
        for (int cveCount = random.nextInt(3); cveCount > 0; cveCount--) {
            titleParts.add(TITLE_CVE_IDS.get(random.nextInt(TITLE_CVE_IDS.size())));
        }
        // 게시일: 최근 쪽에 몰리게 (관련 기사 30일·제품 ±14일 안에 여러 건)
        Instant publishedAt = now.minus(Duration.ofDays(random.nextInt(4) == 0 ? random.nextInt(400) : random.nextInt(40)))
                .minus(Duration.ofMinutes(random.nextInt(1_000)));
        Article article = articleRepository.save(Article.create(source, new ArticleDraft(source.getKind(), ArticleRegion.OVERSEAS,
                String.join(" ", titleParts), "https://example.test/equivalence/" + index, source.getDisplayName(), publishedAt,
                false, null, null, null, false, false), publishedAt));
        String subjectName = random.nextInt(5) == 0 ? null : SUBJECT_NAMES.get(random.nextInt(SUBJECT_NAMES.size()));
        String cveId = random.nextInt(6) == 0 ? "CVE-2026-" + (5000 + index) : null;
        jdbcTemplate.update("update article set subject_name = ?, topic = ?, cve_id = ?, is_kev = ?, cvss_score = ? where id = ?",
                subjectName, TOPICS.get(random.nextInt(TOPICS.size())), cveId, random.nextInt(4) == 0,
                random.nextBoolean() ? null : random.nextInt(100) / 10.0, article.getId());
        for (String keyword : KEYWORDS) {
            if (random.nextInt(4) == 0) {
                jdbcTemplate.update("insert into article_keyword (article_id, keyword) values (?, ?)", article.getId(), keyword);
            }
        }
    }
}
