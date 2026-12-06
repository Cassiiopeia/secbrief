package kr.suhsaechan.secbrief.application.admin.classification;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import kr.suhsaechan.secbrief.advisory.catalog.proposal.ArticleCatalogProposalService;
import kr.suhsaechan.secbrief.advisory.classification.ArticleClassificationService;
import kr.suhsaechan.secbrief.advisory.constant.AiStatus;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.ArticleTopicCode;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 분류 관리: 제품 후보 모으기, 일반 주제 AI 다시 판단, 기사 전체 다시 분류, 승인 기본 code
 * 후보 승인·합치기·무시는 공통 검토 큐 (CatalogReviewKindHandler + ReviewQueueService, #168)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminClassificationService {

    // 일반 주제 다시 판단: 게시일 최근 30일, 최대 300건 (AI 하루 예산 가드는 그대로 탐)
    static final Duration GENERAL_REANALYSIS_WINDOW = Duration.ofDays(30);
    static final int GENERAL_REANALYSIS_MAXIMUM_COUNT = 300;

    private final ArticleRepository articleRepository;
    private final ArticleCatalogProposalService articleCatalogProposalService;
    private final ArticleClassificationService articleClassificationService;
    private final Clock clock;

    /** 기존 기사에서 제품 후보 모으기, 반환은 살펴본 기사 수 */
    public int collectProductProposals() {
        return articleCatalogProposalService.collectProductProposals();
    }

    /** 일반 주제 기사 AI 다시 판단 (최근 30일, 최대 300건), 반환은 대기로 돌린 수 */
    @Transactional
    public int requestGeneralTopicReanalysis() {
        Instant since = clock.instant().minus(GENERAL_REANALYSIS_WINDOW);
        List<Long> articleIds = articleRepository.findAiReanalysisTargetIds(since, ArticleTopicCode.GENERAL,
                AiStatus.DONE, Limit.of(GENERAL_REANALYSIS_MAXIMUM_COUNT));
        if (articleIds.isEmpty()) {
            return 0;
        }
        int requestedCount = articleRepository.requestAiReanalysis(articleIds, AiStatus.PENDING);
        log.info("[admin classification] general topic reanalysis requested : articles={}", requestedCount);
        return requestedCount;
    }

    /** 번역이 버려진 해외 기사 다시 번역 (최근 30일, 최대 300건), 반환은 대기로 돌린 수 */
    @Transactional
    public int requestMissingTranslationReanalysis() {
        Instant since = clock.instant().minus(GENERAL_REANALYSIS_WINDOW);
        List<Long> articleIds = articleRepository.findTranslationMissingTargetIds(since, ArticleRegion.OVERSEAS,
                AiStatus.DONE, Limit.of(GENERAL_REANALYSIS_MAXIMUM_COUNT));
        if (articleIds.isEmpty()) {
            return 0;
        }
        int requestedCount = articleRepository.requestAiReanalysis(articleIds, AiStatus.PENDING);
        log.info("[admin classification] missing translation reanalysis requested : articles={}", requestedCount);
        return requestedCount;
    }

    /** 기사 전체 규칙 다시 분류 (분류 틱이 차례로, 알림은 다시 보내지 않음) */
    public int requestReclassificationOfAll() {
        return articleClassificationService.requestReclassificationOfAll();
    }

    /** 승인 입력 기본 code: 영문·숫자 이름이면 주제는 UPPER_SNAKE, 그 밖은 소문자-하이픈 (한글 이름이면 빈 글자) */
    public static String toSuggestedCode(CatalogTagKind kind, String displayName) {
        String asciiWords = displayName == null ? "" : displayName.strip().replaceAll("[^A-Za-z0-9]+", " ").strip();
        if (asciiWords.isEmpty() || !displayName.strip().matches("[\\x20-\\x7E]+")) {
            return "";
        }
        return kind == CatalogTagKind.TOPIC
                ? asciiWords.toUpperCase(Locale.ROOT).replace(' ', '_')
                : asciiWords.toLowerCase(Locale.ROOT).replace(' ', '-');
    }
}
