package kr.suhsaechan.secbrief.application.admin.classification;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTagContent;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTopicContent;
import kr.suhsaechan.secbrief.advisory.catalog.proposal.ArticleCatalogProposalService;
import kr.suhsaechan.secbrief.advisory.catalog.proposal.CatalogProposal;
import kr.suhsaechan.secbrief.advisory.catalog.proposal.CatalogProposalRepository;
import kr.suhsaechan.secbrief.advisory.classification.ArticleClassificationService;
import kr.suhsaechan.secbrief.advisory.constant.AiStatus;
import kr.suhsaechan.secbrief.advisory.constant.ArticleTopicCode;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.application.admin.catalog.AdminCatalogTagService;
import kr.suhsaechan.secbrief.application.admin.catalog.AdminCatalogTopicService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 분류 관리: 후보 승인·합치기·무시, 제품 후보 모으기, 일반 주제 AI 다시 판단, 기사 전체 다시 분류
 * 승인·합치기 > 근거 기사 재분류 (주제는 일반인 기사만 바로, 분야·제품은 분류 틱 대기, AI 호출 없음)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminClassificationService {

    // 일반 주제 다시 판단: 게시일 최근 30일, 최대 300건 (AI 하루 예산 가드는 그대로 탐)
    static final Duration GENERAL_REANALYSIS_WINDOW = Duration.ofDays(30);
    static final int GENERAL_REANALYSIS_MAXIMUM_COUNT = 300;
    // 승인으로 만든 항목의 순서 (기존 시드 사이 뒤쪽, 그 밖(999) 앞)
    static final int APPROVED_DISPLAY_ORDER = 500;

    private final CatalogProposalRepository catalogProposalRepository;
    private final ArticleRepository articleRepository;
    private final AdminCatalogTagService adminCatalogTagService;
    private final AdminCatalogTopicService adminCatalogTopicService;
    private final ArticleCatalogProposalService articleCatalogProposalService;
    private final ArticleClassificationService articleClassificationService;
    private final Clock clock;

    /** 승인: 대기 확인 > 새 항목(후보 이름을 별칭으로) > 근거 기사 재분류 > 승인 표시, 반환은 재분류한 기사 수 */
    @Transactional
    public int approve(long proposalId, CatalogProposalApproval approval) {
        CatalogProposal proposal = findPending(proposalId);
        String createdCode = switch (proposal.getKind()) {
            case TOPIC -> adminCatalogTopicService.create(approval.code(), new CatalogTopicContent(approval.name(),
                    approval.shortName(), approval.aiDescription(), proposal.getDisplayName(), APPROVED_DISPLAY_ORDER)).getCode();
            case FIELD, PRODUCT -> adminCatalogTagService.create(proposal.getKind(), approval.code(),
                    toTagContent(proposal, approval)).getCode();
            default -> throw new CustomException(ErrorCode.CATALOG_PROPOSAL_TARGET_INVALID);
        };
        int reassignedCount = reassignArticles(proposal, createdCode);
        proposal.approve(createdCode, clock.instant());
        log.info("[admin classification] approved : kind={}, code={}, articles={}", proposal.getKind(), createdCode,
                reassignedCount);
        return reassignedCount;
    }

    /** 합치기: 대기 확인 > 대상 항목 별칭에 후보 이름 > 근거 기사 재분류 > 합침 표시 */
    @Transactional
    public int merge(long proposalId, String targetCode) {
        CatalogProposal proposal = findPending(proposalId);
        String normalizedTargetCode = targetCode == null ? "" : targetCode.strip();
        switch (proposal.getKind()) {
            case TOPIC -> adminCatalogTopicService.addMatchTerm(normalizedTargetCode, proposal.getDisplayName());
            case FIELD, PRODUCT -> adminCatalogTagService.addMatchTerm(proposal.getKind(), normalizedTargetCode,
                    proposal.getDisplayName());
            default -> throw new CustomException(ErrorCode.CATALOG_PROPOSAL_TARGET_INVALID);
        }
        int reassignedCount = reassignArticles(proposal, normalizedTargetCode);
        proposal.merge(normalizedTargetCode, clock.instant());
        log.info("[admin classification] merged : kind={}, target={}, articles={}", proposal.getKind(),
                normalizedTargetCode, reassignedCount);
        return reassignedCount;
    }

    /** 무시: 같은 이름이 다시 나와도 대기로 올리지 않음 */
    @Transactional
    public CatalogProposal ignore(long proposalId) {
        CatalogProposal proposal = findPending(proposalId);
        proposal.ignore(clock.instant());
        return proposal;
    }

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

    private CatalogProposal findPending(long proposalId) {
        CatalogProposal proposal = catalogProposalRepository.findById(proposalId)
                .orElseThrow(() -> new CustomException(ErrorCode.CATALOG_PROPOSAL_NOT_FOUND));
        if (!proposal.isPending()) {
            throw new CustomException(ErrorCode.CATALOG_PROPOSAL_ALREADY_RESOLVED);
        }
        return proposal;
    }

    // 근거 기사 재분류 (종류별), 반환은 바꾼·대기로 돌린 기사 수
    private int reassignArticles(CatalogProposal proposal, String code) {
        List<Long> articleIds = catalogProposalRepository.findArticleIds(proposal.getId());
        if (articleIds.isEmpty()) {
            return 0;
        }
        return switch (proposal.getKind()) {
            case TOPIC -> articleRepository.changeGeneralTopic(articleIds, code, ArticleTopicCode.GENERAL);
            case FIELD -> articleRepository.requestReclassificationWithAiField(articleIds, code);
            default -> articleRepository.requestReclassification(articleIds);
        };
    }

    // 분야: 이름·낱말만, 제품: + 기술 분야·인기 묶음 (참조 검증은 AdminCatalogTagService)
    private static CatalogTagContent toTagContent(CatalogProposal proposal, CatalogProposalApproval approval) {
        boolean isProduct = proposal.getKind() == CatalogTagKind.PRODUCT;
        return new CatalogTagContent(approval.name(), approval.shortName(),
                isProduct ? approval.groupCode() : null, isProduct ? approval.fieldCode() : null,
                proposal.getDisplayName(), false, APPROVED_DISPLAY_ORDER);
    }
}
