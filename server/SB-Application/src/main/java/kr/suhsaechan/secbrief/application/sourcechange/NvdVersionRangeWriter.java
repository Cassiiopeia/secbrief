package kr.suhsaechan.secbrief.application.sourcechange;

import kr.suhsaechan.secbrief.advisory.collector.NvdCveRecord;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactLabel;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * NVD 영향 버전 범위 1건 저장 (건마다 짧은 트랜잭션 + 행 잠금: 수집 병합·요약 기록과 같은 행을 덮지 않게)
 */
@Component
@RequiredArgsConstructor
public class NvdVersionRangeWriter {

    private final ArticleRepository articleRepository;

    @Transactional
    public boolean write(Long articleId, NvdCveRecord record) {
        return articleRepository.findByIdForUpdate(articleId).orElseThrow()
                .replaceAffectedVersionRanges(record.sourceFacts().stream()
                        .filter(sourceFact -> SourceFactLabel.AFFECTED_VERSION_RANGE.equals(sourceFact.label()))
                        .toList());
    }
}
