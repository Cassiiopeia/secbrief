package kr.suhsaechan.secbrief.web.story;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.constant.ArticleImportance;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.dto.ArticleDetailResponse;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;
import kr.suhsaechan.secbrief.advisory.dto.ArticleSearchCondition;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.ArticleEmbedding;
import kr.suhsaechan.secbrief.advisory.repository.ArticleEmbeddingRepository;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.service.ArticleDetailQueryService;
import kr.suhsaechan.secbrief.advisory.service.ArticleQueryService;
import kr.suhsaechan.secbrief.advisory.story.ArticleStory;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryMemberRepository;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryRepository;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchReason;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryWriter;
import kr.suhsaechan.secbrief.advisory.story.StoryJoinSource;
import kr.suhsaechan.secbrief.advisory.story.StoryMatch;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchLevel;
import kr.suhsaechan.secbrief.advisory.story.StoryPairKey;
import kr.suhsaechan.secbrief.application.review.story.StoryPairReviewKindHandler;
import kr.suhsaechan.secbrief.common.review.ReviewAction;
import kr.suhsaechan.secbrief.common.review.ReviewActionInput;
import kr.suhsaechan.secbrief.common.review.ReviewItem;
import kr.suhsaechan.secbrief.common.review.ReviewItemRepository;
import kr.suhsaechan.secbrief.common.review.ReviewItemStatus;
import kr.suhsaechan.secbrief.common.review.ReviewQueueService;
import kr.suhsaechan.secbrief.application.admin.story.AdminStoryQueryService;
import kr.suhsaechan.secbrief.application.admin.story.AdminStoryService;
import kr.suhsaechan.secbrief.application.admin.story.AdminStorySummary;
import kr.suhsaechan.secbrief.application.story.ArticleStoryClusterService;
import kr.suhsaechan.secbrief.application.story.StoryClusterResult;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.web.support.ArticleTestWriter;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 같은 사건 묶기 흐름 (DB, #163): 묶기 틱(같은 CVE·같은 이름 + 유사도 바로 묶음, 낮은 유사도 후보) > 목록 접기·상세 같은 사건 보도
 * > 관리자 후보 묶기·무시(공통 검토 큐, 다시 올리지 않음)·이미 묶였으면 system 처리, 나누기·합치기·대표 바꾸기·판정 다시 하기
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(ArticleTestWriter.class)
class ArticleStoryFlowTest extends PostgresContainerTestSupport {

    private static final String EMBEDDING_MODEL = "test-embedding";

    @Autowired
    private ArticleTestWriter articleTestWriter;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private ArticleEmbeddingRepository articleEmbeddingRepository;
    @Autowired
    private ArticleStoryClusterService articleStoryClusterService;
    @Autowired
    private ArticleStoryRepository articleStoryRepository;
    @Autowired
    private ArticleStoryMemberRepository articleStoryMemberRepository;
    @Autowired
    private ReviewItemRepository reviewItemRepository;
    @Autowired
    private ReviewQueueService reviewQueueService;
    @Autowired
    private ArticleStoryWriter articleStoryWriter;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ArticleQueryService articleQueryService;
    @Autowired
    private ArticleDetailQueryService articleDetailQueryService;
    @Autowired
    private AdminStoryService adminStoryService;
    @Autowired
    private AdminStoryQueryService adminStoryQueryService;

    private Instant now;

    @BeforeEach
    void clearArticles() {
        // 묶음·판정 표·후보 근거는 기사 삭제에 따라 지워짐 (on delete cascade), 후보 대상은 직접
        articleRepository.deleteAll();
        jdbcTemplate.update("delete from review_item where kind_code = ?", StoryPairKey.REVIEW_KIND_CODE);
        now = Instant.now();
    }

    @Test
    void sameCveJoinsAdvisoryAndNewsAndCollapsesListToNewestMatchingArticle() {
        Article news = articleTestWriter.saveSourceArticle(SourceCode.THE_HACKER_NEWS,
                "Hackers exploit CVE-2026-41001 in Ivanti EPMM", now.minus(Duration.ofDays(2)), false);
        Article advisory = articleTestWriter.saveSourceArticle(SourceCode.KISA,
                "Ivanti 제품 보안 업데이트 권고 (CVE-2026-41001)", now.minus(Duration.ofDays(1)), false);
        Article unrelatedNews = articleTestWriter.saveSourceArticle(SourceCode.DAILYSECU,
                "다른 회사 개인정보 유출", now.minus(Duration.ofHours(30)), false);

        StoryClusterResult clusterResult = articleStoryClusterService.clusterPendingArticles();

        assertThat(clusterResult.checkedCount()).isEqualTo(3);
        assertThat(clusterResult.joinedCount()).isEqualTo(1);
        ArticleStory story = articleStoryRepository.findAll().getFirst();
        assertThat(story.getArticleCount()).isEqualTo(2);
        // 대표: 공지 > 뉴스
        assertThat(story.getLeadArticleId()).isEqualTo(advisory.getId());
        assertThat(articleStoryMemberRepository.findById(news.getId()).orElseThrow().getMatchReason())
                .isIn(StoryMatchReason.SAME_CVE, StoryMatchReason.FIRST);

        // 접기: 조건 없음 > 묶음에서 가장 최근 1건(공지) + 묶이지 않은 기사, 뉴스만 > 묶음의 뉴스가 대표로
        assertThat(findCollapsedIds(null)).containsExactly(advisory.getId(), unrelatedNews.getId());
        assertThat(findCollapsedIds(ArticleKind.NEWS)).containsExactly(unrelatedNews.getId(), news.getId());
        // 접기를 보내지 않는 이전 앱: 그대로 3건, 묶음 요약은 함께 실림
        List<ArticleResponse> uncollapsedArticles = articleQueryService.findArticles(searchAll(null)).items();
        assertThat(uncollapsedArticles).hasSize(3);
        assertThat(uncollapsedArticles).filteredOn(article -> article.id().equals(news.getId()))
                .singleElement().satisfies(article -> assertThat(article.story().articleCount()).isEqualTo(2));

        // 상세: 같은 사건 보도 (자기 자신 제외, 대표 표시)
        ArticleDetailResponse newsDetail = articleDetailQueryService.findArticleDetail(news.getId());
        assertThat(newsDetail.article().story().id()).isEqualTo(story.getId());
        assertThat(newsDetail.storyArticles()).singleElement().satisfies(storyArticle -> {
            assertThat(storyArticle.article().id()).isEqualTo(advisory.getId());
            assertThat(storyArticle.isLead()).isTrue();
        });
        assertThat(articleDetailQueryService.findArticleDetail(unrelatedNews.getId()).storyArticles()).isEmpty();

        // 판정 끝난 기사는 다음 틱에 다시 보지 않음
        assertThat(articleStoryClusterService.clusterPendingArticles().checkedCount()).isZero();
    }

    @Test
    void sameSubjectWithHighSimilarityJoinsAndLowSimilarityBecomesProposal() {
        Article firstNews = saveNewsWithSubject(SourceCode.THE_HACKER_NEWS, "Fortinet patches FortiWeb zero-day",
                "Fortinet", 2);
        Article followUpNews = saveNewsWithSubject(SourceCode.DAILYSECU, "포티넷 FortiWeb 제로데이 패치", "Fortinet", 1);
        Article similarOtherNews = saveNewsWithSubject(SourceCode.DAILYSECU, "웹 방화벽 제로데이 주의", null, 1);
        saveEmbedding(firstNews, 1.0f, 0.0f);
        // 같은 이름 + 0.85 > 바로 묶음
        saveEmbedding(followUpNews, 0.85f, (float) Math.sqrt(1 - 0.85 * 0.85));
        // 이름 없음 + 다른 매체 0.78 > 후보
        saveEmbedding(similarOtherNews, 0.78f, -(float) Math.sqrt(1 - 0.78 * 0.78));

        StoryClusterResult clusterResult = articleStoryClusterService.clusterPendingArticles();

        assertThat(clusterResult.joinedCount()).isEqualTo(1);
        assertThat(clusterResult.proposedCount()).isEqualTo(1);
        assertThat(articleStoryMemberRepository.findById(followUpNews.getId()).orElseThrow().getMatchReason())
                .isIn(StoryMatchReason.SAME_SUBJECT, StoryMatchReason.FIRST);
        // 후보: 공통 검토 큐 STORY_PAIR, 근거는 두 기사, 나온 곳은 이유·유사도
        ReviewItem proposal = findPairItem(firstNews, similarOtherNews);
        assertThat(proposal.getStatus()).isEqualTo(ReviewItemStatus.PENDING);
        assertThat(proposal.getEvidenceCount()).isEqualTo(2);
        assertThat(proposal.getOrigin()).isEqualTo("SIMILAR_TITLE:0.780");
        assertThat(adminStoryQueryService.loadPendingProposals()).singleElement().satisfies(itemView -> {
            assertThat(itemView.originLabel()).isEqualTo("제목 비슷 · 유사도 0.780");
            assertThat(itemView.row().sampleTexts()).hasSize(2);
        });

        // 관리자 묶기 > 같은 묶음 3건, 다시 처리하면 거절
        reviewQueueService.process(proposal.getId(), StoryPairReviewKindHandler.JOIN_ACTION, ReviewActionInput.empty(), "qa");
        ArticleStory story = articleStoryRepository.findById(
                articleStoryMemberRepository.findById(similarOtherNews.getId()).orElseThrow().getStoryId()).orElseThrow();
        assertThat(story.getArticleCount()).isEqualTo(3);
        assertThat(reviewItemRepository.findById(proposal.getId()).orElseThrow().getStatus()).isEqualTo(ReviewItemStatus.RESOLVED);
        assertThatThrownBy(() -> reviewQueueService.process(proposal.getId(), ReviewAction.IGNORE_CODE, ReviewActionInput.empty(), "qa"))
                .isInstanceOf(CustomException.class);

        AdminStorySummary summary = adminStoryQueryService.loadSummary();
        assertThat(summary.storyCount()).isEqualTo(1);
        assertThat(summary.recentNewsCount()).isEqualTo(3);
        // 묶음마다 대표 1건 빼고 2건이 중복
        assertThat(summary.recentNewsDuplicateCount()).isEqualTo(2);
        assertThat(adminStoryQueryService.loadRecentAutoStories()).singleElement()
                .satisfies(storyRow -> assertThat(storyRow.articles()).hasSize(3));
    }

    @Test
    void ignoredProposalIsNotProposedAgainAfterRecheck() {
        Article firstNews = saveNewsWithSubject(SourceCode.THE_HACKER_NEWS, "Hospital hit by ransomware", null, 2);
        Article otherNews = saveNewsWithSubject(SourceCode.DAILYSECU, "병원 랜섬웨어 피해", null, 1);
        saveEmbedding(firstNews, 1.0f, 0.0f);
        saveEmbedding(otherNews, 0.78f, (float) Math.sqrt(1 - 0.78 * 0.78));
        articleStoryClusterService.clusterPendingArticles();
        ReviewItem proposal = findPairItem(firstNews, otherNews);

        reviewQueueService.process(proposal.getId(), ReviewAction.IGNORE_CODE, ReviewActionInput.empty(), "qa");
        assertThat(adminStoryService.requestRecheck()).isEqualTo(2);
        StoryClusterResult recheckResult = articleStoryClusterService.clusterPendingArticles();

        assertThat(recheckResult.checkedCount()).isEqualTo(2);
        assertThat(recheckResult.proposedCount()).isZero();
        assertThat(reviewItemRepository.findById(proposal.getId()).orElseThrow().getStatus()).isEqualTo(ReviewItemStatus.IGNORED);
        assertThat(articleStoryRepository.count()).isZero();
    }

    @Test
    void pendingProposalIsResolvedBySystemWhenArticlesAlreadyJoined() {
        Article firstNews = saveNewsWithSubject(SourceCode.THE_HACKER_NEWS, "Bank hit by DDoS", null, 2);
        Article otherNews = saveNewsWithSubject(SourceCode.DAILYSECU, "은행 디도스 공격", null, 1);
        saveEmbedding(firstNews, 1.0f, 0.0f);
        saveEmbedding(otherNews, 0.78f, (float) Math.sqrt(1 - 0.78 * 0.78));
        articleStoryClusterService.clusterPendingArticles();
        ReviewItem proposal = findPairItem(firstNews, otherNews);

        // 다른 처리(관리자 합치기 등)로 두 기사가 이미 같은 묶음 > 다음 틱이 후보를 system 으로 처리
        articleStoryWriter.join(firstNews.getId(), otherNews.getId(),
                new StoryMatch(StoryMatchLevel.AUTO, StoryMatchReason.ADMIN, 1.0), StoryJoinSource.ADMIN, now);
        articleStoryClusterService.clusterPendingArticles();

        ReviewItem resolvedProposal = reviewItemRepository.findById(proposal.getId()).orElseThrow();
        assertThat(resolvedProposal.getStatus()).isEqualTo(ReviewItemStatus.RESOLVED);
        assertThat(resolvedProposal.getResolvedBy()).isEqualTo("system");
    }

    @Test
    void splitMergeAndLeadChangeKeepStoriesConsistent() {
        Article firstNews = articleTestWriter.saveSourceArticle(SourceCode.THE_HACKER_NEWS,
                "CVE-2026-42001 exploited", now.minus(Duration.ofDays(3)), false);
        Article secondNews = articleTestWriter.saveSourceArticle(SourceCode.DAILYSECU,
                "CVE-2026-42001 악용 확인", now.minus(Duration.ofDays(2)), false);
        Article thirdNews = articleTestWriter.saveSourceArticle(SourceCode.BLEEPING_COMPUTER,
                "CVE-2026-42001 긴급 패치", now.minus(Duration.ofDays(1)), false);
        Article otherFirstNews = articleTestWriter.saveSourceArticle(SourceCode.THE_HACKER_NEWS,
                "CVE-2026-42999 exploited", now.minus(Duration.ofDays(2)), false);
        Article otherSecondNews = articleTestWriter.saveSourceArticle(SourceCode.DAILYSECU,
                "CVE-2026-42999 악용 확인", now.minus(Duration.ofDays(1)), false);
        articleStoryClusterService.clusterPendingArticles();
        long storyId = articleStoryMemberRepository.findById(firstNews.getId()).orElseThrow().getStoryId();
        long otherStoryId = articleStoryMemberRepository.findById(otherFirstNews.getId()).orElseThrow().getStoryId();
        assertThat(articleStoryRepository.findById(storyId).orElseThrow().getArticleCount()).isEqualTo(3);

        // 대표 바꾸기: 고정, 묶음 밖 기사는 거절
        assertThat(adminStoryService.changeLead(storyId, thirdNews.getId()).isLeadFixed()).isTrue();
        assertThatThrownBy(() -> adminStoryService.changeLead(storyId, otherFirstNews.getId()))
                .isInstanceOf(CustomException.class);

        // 나누기: 3건 > 2건, 다시 판정해도 다시 묶지 않음
        assertThat(adminStoryService.splitArticle(secondNews.getId())).isPresent();
        adminStoryService.requestRecheck();
        articleStoryClusterService.clusterPendingArticles();
        assertThat(articleStoryMemberRepository.findById(secondNews.getId())).isEmpty();
        assertThat(adminStoryQueryService.loadSummary().autoJoinedSplitArticleCount()).isEqualTo(1);

        // 합치기: 다른 묶음 기사가 옮겨 오고 옮긴 묶음은 없어짐
        ArticleStory mergedStory = adminStoryService.mergeStories(otherStoryId, storyId);
        assertThat(mergedStory.getArticleCount()).isEqualTo(4);
        assertThat(mergedStory.getLeadArticleId()).isEqualTo(thirdNews.getId());
        assertThat(articleStoryRepository.findById(otherStoryId)).isEmpty();
        assertThat(articleStoryMemberRepository.findById(otherSecondNews.getId()).orElseThrow().getStoryId()).isEqualTo(storyId);

        // 2건 묶음에서 나누면 묶음이 풀림
        long remainingStoryId = articleStoryMemberRepository.findById(firstNews.getId()).orElseThrow().getStoryId();
        adminStoryService.splitArticle(firstNews.getId());
        adminStoryService.splitArticle(otherFirstNews.getId());
        adminStoryService.splitArticle(otherSecondNews.getId());
        assertThat(articleStoryRepository.findById(remainingStoryId)).isEmpty();
        assertThat(articleStoryMemberRepository.count()).isZero();
    }

    private ReviewItem findPairItem(Article firstArticle, Article secondArticle) {
        return reviewItemRepository.findByKindCodeAndTargetKey(StoryPairKey.REVIEW_KIND_CODE,
                StoryPairKey.of(firstArticle.getId(), secondArticle.getId()).toTargetKey()).orElseThrow();
    }

    private List<Long> findCollapsedIds(ArticleKind kind) {
        return articleQueryService.findArticles(searchAll(kind), true).items().stream().map(ArticleResponse::id).toList();
    }

    private static ArticleSearchCondition searchAll(ArticleKind kind) {
        return new ArticleSearchCondition(kind, null, null, null, null, null, null, null, null);
    }

    private Article saveNewsWithSubject(String sourceCode, String title, String subjectName, int publishedDaysAgo) {
        Article article = articleTestWriter.saveSourceArticle(sourceCode, title,
                now.minus(Duration.ofDays(publishedDaysAgo)).minus(Duration.ofMinutes(articleRepository.count())), false);
        article.applyAiAnalysis("GENERAL", null, ArticleImportance.ROUTINE, subjectName);
        return articleRepository.save(article);
    }

    // 2차원 단위 벡터 (코사인 = 첫 성분, 기준 벡터 (1, 0) 과 비교)
    private void saveEmbedding(Article article, float firstComponent, float secondComponent) {
        articleEmbeddingRepository.save(ArticleEmbedding.create(article.getId(), EMBEDDING_MODEL,
                new float[]{firstComponent, secondComponent}, now));
    }
}
