package kr.suhsaechan.secbrief.application.paper;

import java.time.Clock;
import kr.suhsaechan.secbrief.advisory.paper.PaperNormalizer;
import kr.suhsaechan.secbrief.advisory.paper.PaperRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 초록 다시 받기 결과 기록 (#221, 건마다 짧은 트랜잭션 + 행 잠금): 시도 시각 + 받은 초록(정리·80자 이상만) 채우기
 * 받는 사이 다른 경로가 초록을 채웠으면 덮지 않음
 */
@Component
@RequiredArgsConstructor
public class PaperAbstractFetchRecorder {

    private final PaperRepository paperRepository;
    private final Clock clock;

    /** @return 초록을 채웠는지 (못 찾음·짧음·이미 있음이면 false) */
    @Transactional
    public boolean recordFetchedAbstract(long paperId, String fetchedAbstractText) {
        String usableAbstractText = PaperNormalizer.toUsableAbstractText(fetchedAbstractText);
        return paperRepository.findByIdForUpdate(paperId)
                .map(paper -> paper.fillFetchedAbstract(usableAbstractText, clock.instant()))
                .orElse(false);
    }
}
