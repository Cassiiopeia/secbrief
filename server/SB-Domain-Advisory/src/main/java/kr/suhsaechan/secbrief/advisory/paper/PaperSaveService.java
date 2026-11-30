package kr.suhsaechan.secbrief.advisory.paper;

import java.time.Instant;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 논문 1건 저장 (건마다 트랜잭션): 이 출처에서 받은 항목 > 중복, 다른 출처의 같은 논문(DOI > 제목 키) > 합침, 그 밖은 새 논문
 * 합치든 새로 만들든 출처 항목 연결(paper_source_item)을 남김 (다음 수집의 중복 판정)
 */
@Service
@RequiredArgsConstructor
public class PaperSaveService {

    private final PaperRepository paperRepository;
    private final PaperSourceItemRepository paperSourceItemRepository;

    @Transactional
    public PaperSaveOutcome saveOrMerge(Source source, PaperDraft draft, Instant collectedAt) {
        if (paperSourceItemRepository.existsBySourceIdAndExternalId(source.getId(), draft.externalId())) {
            return PaperSaveOutcome.DUPLICATE;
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
