package kr.suhsaechan.secbrief.advisory.paper;

import java.time.Instant;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 논문 1건 저장 (건마다 트랜잭션): 이 출처에서 받은 항목 > 중복 (초록 없던 논문이면 초록만 채움), 다른 출처의 같은 논문(DOI > 제목 키) > 합침, 그 밖은 새 논문
 * 합치든 새로 만들든 출처 항목 연결(paper_source_item)을 남김 (다음 수집의 중복 판정)
 */
@Service
@RequiredArgsConstructor
public class PaperSaveService {

    private final PaperRepository paperRepository;
    private final PaperSourceItemRepository paperSourceItemRepository;

    @Transactional
    public PaperSaveOutcome saveOrMerge(Source source, PaperDraft draft, Instant collectedAt) {
        Optional<PaperSourceItem> knownSourceItem = paperSourceItemRepository.findFirstBySourceIdAndExternalId(
                source.getId(), draft.externalId());
        if (knownSourceItem.isPresent()) {
            return fillMissingAbstractOfKnownPaper(knownSourceItem.get(), draft);
        }
        Optional<Paper> samePaper = findSamePaper(draft);
        if (samePaper.isPresent()) {
            boolean isChanged = samePaper.get().mergeFrom(draft);
            linkSourceItem(source, draft, samePaper.get(), collectedAt);
            return isChanged ? PaperSaveOutcome.MERGED : PaperSaveOutcome.DUPLICATE;
        }
        Paper paper = paperRepository.save(Paper.create(source, draft, collectedAt));
        linkSourceItem(source, draft, paper, collectedAt);
        return PaperSaveOutcome.CREATED;
    }

    // 같은 출처 다시 수집: 초록 범위가 넓어져 초록이 새로 온 경우만 채움 (USENIX 일정 페이지 등, #221)
    private PaperSaveOutcome fillMissingAbstractOfKnownPaper(PaperSourceItem knownSourceItem, PaperDraft draft) {
        if (!draft.hasAbstract()) {
            return PaperSaveOutcome.DUPLICATE;
        }
        boolean isFilled = paperRepository.findByIdForUpdate(knownSourceItem.getPaperId())
                .map(paper -> paper.fillMissingAbstract(draft))
                .orElse(false);
        return isFilled ? PaperSaveOutcome.MERGED : PaperSaveOutcome.DUPLICATE;
    }

    // 같은 논문: DOI 가 같거나 (DOI 로 못 찾으면) 정규화한 제목이 같음
    private Optional<Paper> findSamePaper(PaperDraft draft) {
        if (draft.doi() != null) {
            Optional<Paper> sameDoiPaper = paperRepository.findFirstByDoiOrderByIdAsc(draft.doi());
            if (sameDoiPaper.isPresent()) {
                return sameDoiPaper;
            }
        }
        return paperRepository.findFirstByTitleKeyOrderByIdAsc(draft.titleKey());
    }

    private void linkSourceItem(Source source, PaperDraft draft, Paper paper, Instant collectedAt) {
        paperSourceItemRepository.save(PaperSourceItem.of(source.getId(), draft.externalId(), paper.getId(), collectedAt));
    }
}
