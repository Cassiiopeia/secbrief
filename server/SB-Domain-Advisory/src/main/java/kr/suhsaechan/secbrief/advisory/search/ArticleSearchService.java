package kr.suhsaechan.secbrief.advisory.search;

import com.github.benmanes.caffeine.cache.AsyncCache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.constant.ArticleSearchMode;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;
import kr.suhsaechan.secbrief.advisory.dto.ArticleSearchResponse;
import kr.suhsaechan.secbrief.advisory.embedding.TextEmbeddingProvider;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.service.ArticleSpecifications;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.ExceptionLogText;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

/**
 * 기사 검색: 요청 확인 > 의미 검색 준비(질의 임베딩 캐시·제공자 + 임베딩 캐시 최신화)를 띄움 > 글자 일치 검색(카탈로그 별칭 넓히기, #166) > 대기 상한 안에 준비되면 의미 검색 결과 앞 + 글자 일치 결과 뒤 (#135)
 * 대기 상한을 넘기면 글자 일치 결과만 바로 응답 (준비는 계속돼 같은 질의의 다음 검색은 캐시로), 질의 문자열은 로그에 남기지 않음 (길이만)
 */
@Slf4j
@Service
public class ArticleSearchService {

    // 의미 검색 준비를 기다리는 상한 (밀리초, 검색 시작 기준): 넘으면 글자 일치 결과만 응답 (검색 응답 1초 이내, #135)
    private static final long SEMANTIC_WAIT_LIMIT_MILLISECONDS = 800;
    // 질의 임베딩 캐시: 최대 2천 건 (1024차원 x 4바이트 x 2천 = 약 8MB), 하루 뒤 만료 (같은 모델·같은 질의는 같은 벡터)
    private static final long MAXIMUM_CACHED_QUERY_EMBEDDING_COUNT = 2_000;
    private static final Duration QUERY_EMBEDDING_CACHE_DURATION = Duration.ofDays(1);

    private final TextEmbeddingProvider textEmbeddingProvider;
    private final ArticleEmbeddingIndex articleEmbeddingIndex;
    private final ArticleRepository articleRepository;
    private final TagCatalogProvider tagCatalogProvider;
    // 의미 검색 결과로 받아들일 최소 코사인 유사도 (모델마다 분포가 달라 설정값)
    private final double minimumSimilarity;
    private final Duration semanticWaitLimit;
    // 질의 임베딩·캐시 최신화용 가상 스레드 (대기 상한을 넘기면 작업은 두고 응답만 먼저 돌려줌)
    private final ExecutorService semanticPreparationExecutor =
            Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("article-search-embedding-", 0).factory());
    // (모델, 질의) > 질의 벡터: 같은 질의 동시 요청은 제공자를 1번만 부름, 실패한 호출은 캐시에 남지 않음
    private final AsyncCache<QueryEmbeddingKey, float[]> queryVectorByKey = Caffeine.newBuilder()
            .maximumSize(MAXIMUM_CACHED_QUERY_EMBEDDING_COUNT)
            .expireAfterWrite(QUERY_EMBEDDING_CACHE_DURATION)
            .executor(semanticPreparationExecutor)
            .buildAsync();

    @Autowired
    public ArticleSearchService(TextEmbeddingProvider textEmbeddingProvider, ArticleEmbeddingIndex articleEmbeddingIndex,
                                ArticleRepository articleRepository, TagCatalogProvider tagCatalogProvider,
                                @Value("${secbrief.embedding.minimum-similarity}") double minimumSimilarity) {
        this(textEmbeddingProvider, articleEmbeddingIndex, articleRepository, tagCatalogProvider, minimumSimilarity,
                Duration.ofMillis(SEMANTIC_WAIT_LIMIT_MILLISECONDS));
    }

    // 대기 상한을 줄여 확인하는 테스트용
    ArticleSearchService(TextEmbeddingProvider textEmbeddingProvider, ArticleEmbeddingIndex articleEmbeddingIndex,
                         ArticleRepository articleRepository, TagCatalogProvider tagCatalogProvider, double minimumSimilarity,
                         Duration semanticWaitLimit) {
        this.textEmbeddingProvider = textEmbeddingProvider;
        this.articleEmbeddingIndex = articleEmbeddingIndex;
        this.articleRepository = articleRepository;
        this.tagCatalogProvider = tagCatalogProvider;
        this.minimumSimilarity = minimumSimilarity;
        this.semanticWaitLimit = semanticWaitLimit;
    }

    public ArticleSearchResponse search(String query, Integer size) {
        // 요청 확인 (질의 길이, 결과 크기)
        String searchText = ArticleSearchQueryPolicy.toSearchText(query);
        int searchSize = ArticleSearchQueryPolicy.toSearchSize(size);
        long semanticDeadlineNanos = System.nanoTime() + semanticWaitLimit.toNanos();

        // 의미 검색 준비 시작 (다른 스레드) > 그동안 글자 일치 검색 (최신순)
        Optional<CompletableFuture<float[]>> semanticPreparation = startSemanticPreparation(searchText);
        List<Article> keywordArticles = articleRepository.findBy(toKeywordSpecification(searchText),
                fluentQuery -> fluentQuery.sortBy(ArticleSpecifications.NEWEST_FIRST).limit(searchSize).all());

        // 남은 대기 시간 안에 준비된 의미 검색 결과 (있을 때만 채택, 빈 자리는 글자 일치 결과로)
        List<Article> semanticArticles = semanticPreparation
                .map(preparation -> findSemanticArticles(preparation, searchText, searchSize, semanticDeadlineNanos))
                .orElse(List.of());
        if (semanticArticles.isEmpty()) {
            return toResponse(keywordArticles, ArticleSearchMode.KEYWORD, searchText);
        }
        return toResponse(toBlendedArticles(semanticArticles, keywordArticles, searchSize), ArticleSearchMode.SEMANTIC, searchText);
    }

    /** 글자 일치 결과 수 (별칭 넓히기 포함, 의미 검색 없음): 검토 큐 처리 뒤 "이제 N건" 확인 (#166) */
    public long countKeywordMatches(String query) {
        return articleRepository.count(toKeywordSpecification(ArticleSearchQueryPolicy.toSearchText(query)));
    }

    // 글자 일치 조건: 검색어 포함 + 검색어가 가리키는 카탈로그 제품·분야 (별칭 = 분류 카탈로그 원본)
    private Specification<Article> toKeywordSpecification(String searchText) {
        return CatalogSearchExpansion.of(tagCatalogProvider.getCatalog(), searchText).toSpecification(searchText);
    }

    /**
     * 의미 검색 준비: 질의 벡터(캐시 > 제공자) > 임베딩 캐시 최신화, 다른 스레드에서
     * 준비하지 않는 조건 2개: 제공자 미설정, CVE 번호 질의 (글자 일치만)
     */
    private Optional<CompletableFuture<float[]>> startSemanticPreparation(String searchText) {
        if (!textEmbeddingProvider.isAvailable() || ArticleSearchQueryPolicy.isCveIdQuery(searchText)) {
            return Optional.empty();
        }
        String embeddingModel = textEmbeddingProvider.getModelName();
        return Optional.of(findQueryVector(new QueryEmbeddingKey(embeddingModel, searchText))
                .thenApplyAsync(queryVector -> {
                    articleEmbeddingIndex.refreshIfStale(embeddingModel);
                    return queryVector;
                }, semanticPreparationExecutor));
    }

    // 캐시 > 없으면 제공자 호출 (실패한 호출은 캐시가 곧 지우지만, 그 전에 온 요청도 다시 부르게 직접 지우고 1번 더)
    private CompletableFuture<float[]> findQueryVector(QueryEmbeddingKey key) {
        CompletableFuture<float[]> cachedQueryVector = queryVectorByKey.get(key, this::startQueryEmbedding);
        if (!cachedQueryVector.isCompletedExceptionally()) {
            return cachedQueryVector;
        }
        queryVectorByKey.asMap().remove(key, cachedQueryVector);
        return queryVectorByKey.get(key, this::startQueryEmbedding);
    }

    private CompletableFuture<float[]> startQueryEmbedding(QueryEmbeddingKey key, Executor executor) {
        return CompletableFuture.supplyAsync(() -> embedQuery(key.searchText()), executor);
    }

    /**
     * 준비된 질의 벡터 > 유사도 상위 기사 (유사도 높은 순)
     * 빈 목록 조건 2개: 대기 상한 넘김, 제공자·캐시 실패 (호출부가 글자 일치 결과만 씀)
     */
    private List<Article> findSemanticArticles(CompletableFuture<float[]> semanticPreparation, String searchText,
                                               int searchSize, long semanticDeadlineNanos) {
        try {
            long remainingNanos = Math.max(0, semanticDeadlineNanos - System.nanoTime());
            float[] queryVector = semanticPreparation.get(remainingNanos, TimeUnit.NANOSECONDS);
            return findArticlesInOrder(
                    articleEmbeddingIndex.findMostSimilarArticleIds(queryVector, searchSize, minimumSimilarity));
        } catch (TimeoutException exception) {
            log.info("[article search] semantic skipped : waited over {}ms, queryLength={}",
                    semanticWaitLimit.toMillis(), searchText.length());
            return List.of();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return List.of();
        } catch (ExecutionException exception) {
            logSemanticFailure(searchText, exception.getCause());
            return List.of();
        } catch (RuntimeException exception) {
            logSemanticFailure(searchText, exception);
            return List.of();
        }
    }

    // 질의 1건 임베딩: 개수가 다르면 AI_API_ERROR (제공자 실패는 제공자가 AI_API_ERROR)
    private float[] embedQuery(String searchText) {
        List<float[]> embeddings = textEmbeddingProvider.embed(List.of(searchText));
        if (embeddings.size() != 1) {
            throw new CustomException(ErrorCode.AI_API_ERROR, "embedding count mismatch");
        }
        return embeddings.get(0);
    }

    // 의미 검색 결과 앞 + 그 안에 없는 글자 일치 결과 뒤, 최대 searchSize 건
    private static List<Article> toBlendedArticles(List<Article> semanticArticles, List<Article> keywordArticles, int searchSize) {
        Map<Long, Article> blendedArticleById = new LinkedHashMap<>();
        Stream.concat(semanticArticles.stream(), keywordArticles.stream())
                .forEach(article -> blendedArticleById.putIfAbsent(article.getId(), article));
        return blendedArticleById.values().stream().limit(searchSize).toList();
    }

    // ID 순서(유사도 높은 순)대로 기사 조회 (그 사이 지워진 기사는 빠짐)
    private List<Article> findArticlesInOrder(List<Long> articleIds) {
        if (articleIds.isEmpty()) {
            return List.of();
        }
        Map<Long, Article> articleById = articleRepository.findAllById(articleIds).stream()
                .collect(Collectors.toMap(Article::getId, Function.identity()));
        return articleIds.stream().map(articleById::get).filter(Objects::nonNull).toList();
    }

    // 제공자·캐시 실패 기록 (RuntimeException 이 아닌 원인은 종류 이름만)
    private static void logSemanticFailure(String searchText, Throwable cause) {
        String logCause = cause instanceof RuntimeException runtimeException
                ? ExceptionLogText.toLogCause(runtimeException)
                : cause.getClass().getSimpleName();
        log.warn("[article search] semantic failed 502 : fallback to keyword : queryLength={}, cause={}",
                searchText.length(), logCause);
    }

    private static ArticleSearchResponse toResponse(List<Article> articles, ArticleSearchMode searchMode, String searchText) {
        log.info("[article search] searched : mode={}, queryLength={}, results={}",
                searchMode, searchText.length(), articles.size());
        // 원문에서 철회된 기사는 검색 결과에서 뺌 (#153, 글자·의미 검색 공통)
        return new ArticleSearchResponse(articles.stream()
                .filter(article -> !article.getSourceChangeState().isWithdrawn())
                .map(ArticleResponse::from).toList(), searchMode);
    }

    private record QueryEmbeddingKey(String embeddingModel, String searchText) {
    }
}
