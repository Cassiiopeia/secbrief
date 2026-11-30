package kr.suhsaechan.secbrief.application.sourcechange;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.epss.EpssScore;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * EPSS 묶음 1개(100건) 반영: CVE 마다 점수·백분위·기준일 한 줄 갱신 (묶음 1개 = 트랜잭션 1개)
 */
@Component
@RequiredArgsConstructor
public class EpssScoreRecorder {

    private final ArticleRepository articleRepository;

    /** 반환: 갱신한 기사 수 */
    @Transactional
    public int record(List<EpssScore> scores) {
        int updatedCount = 0;
        for (EpssScore score : scores) {
            updatedCount += articleRepository.updateEpss(score.cveId(), score.score(), score.percentile(), score.scoredOn());
        }
        return updatedCount;
    }
}
