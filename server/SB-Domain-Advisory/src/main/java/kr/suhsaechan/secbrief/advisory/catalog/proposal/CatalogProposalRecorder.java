package kr.suhsaechan.secbrief.advisory.catalog.proposal;

import java.time.Clock;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogNameNormalizer;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 후보 1건 기록: 비교 이름이 같은 후보가 있으면 근거 기사만 더함(상태 그대로, 무시한 후보는 다시 올리지 않음), 없으면 새 대기 후보
 * 기존 항목과 같은 이름인지는 부르는 쪽이 먼저 확인 (CatalogNameResolver)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CatalogProposalRecorder {

    // 비교 이름 최소 길이 (한 글자 이름은 잡음)
    static final int MINIMUM_NORMALIZED_LENGTH = 2;

    private final CatalogProposalRepository catalogProposalRepository;
    private final Clock clock;

    /** 호출부 트랜잭션 안 (AI 결과 기록·후보 모으기) */
    @Transactional
    public void record(CatalogTagKind kind, String displayName, CatalogProposalSource source, long articleId) {
        String normalizedName = CatalogNameNormalizer.normalize(displayName);
        if (normalizedName.length() < MINIMUM_NORMALIZED_LENGTH) {
            return;
        }
        Instant now = clock.instant();
        CatalogProposal proposal = catalogProposalRepository.findByKindAndNormalizedName(kind, normalizedName)
                .orElseGet(() -> {
                    log.info("[catalog proposal] created : kind={}, normalizedName={}", kind, normalizedName);
                    return catalogProposalRepository.save(CatalogProposal.create(kind, displayName, source, now));
                });
        proposal.markSeen(now);
        catalogProposalRepository.linkArticle(proposal.getId(), articleId, now);
    }
}
