package kr.suhsaechan.secbrief.application.paper;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperRepository;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperSummaryDraft;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperTitleClassifier.PaperTitleClassification;
import kr.suhsaechan.secbrief.common.review.ReviewItemRecorder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 논문 요약 결과 기록 (건마다 짧은 트랜잭션 + 행 잠금): 성공 > DONE, 실패 > 시도 +1 (3회면 FAILED + 검토 큐), 제목 분류 묶음
 * 요약하는 사이 초록이 바뀌었거나 대기가 아니면 기록하지 않음
 */
@Component
@RequiredArgsConstructor
public class PaperSummaryResultRecorder {

    private final PaperRepository paperRepository;
    private final ReviewItemRecorder reviewItemRecorder;
    private final Clock clock;

    @Transactional
    public boolean recordSuccess(long paperId, String summarizedAbstractHash, PaperSummaryDraft acceptedDraft) {
        Paper paper = paperRepository.findByIdForUpdate(paperId).orElseThrow();
        if (!isStillPending(paper, summarizedAbstractHash)) {
            return false;
        }
        paper.recordSummarySuccess(acceptedDraft.translatedTitle(), acceptedDraft.summary(), acceptedDraft.topicCode(),
                clock.instant());
        return true;
    }

    /** 실패 1회 기록, 이번에 FAILED 가 되면 검토 큐 근거 1건 (같은 트랜잭션) */
    @Transactional
    public void recordFailure(long paperId, String summarizedAbstractHash, String failureReason, boolean hasUnsupportedNumber) {
        Paper paper = paperRepository.findByIdForUpdate(paperId).orElseThrow();
        if (!isStillPending(paper, summarizedAbstractHash)) {
            return;
        }
        if (paper.recordSummaryFailure(failureReason)) {
            reviewItemRecorder.record(PaperSummaryReviewTarget.toSignal(paperId, paper.getDisplayTitle(), failureReason,
                    hasUnsupportedNumber));
        }
    }

    /** 제목 분류 결과 묶음 반영 (응답에 없던 논문도 분류 시각을 남겨 다시 부르지 않음) */
    @Transactional
    public void recordTitleClassifications(List<Long> paperIds, Map<Long, PaperTitleClassification> classificationByPaperId) {
        Instant classifiedAt = clock.instant();
        for (Paper paper : paperRepository.findAllById(paperIds)) {
            PaperTitleClassification classification = classificationByPaperId.get(paper.getId());
            paper.recordTitleClassification(classification == null ? null : classification.translatedTitle(),
                    classification == null ? null : classification.topicCode(), classifiedAt);
        }
    }

    private static boolean isStillPending(Paper paper, String summarizedAbstractHash) {
        return paper.getSummaryStatus() == PaperSummaryStatus.PENDING
                && Objects.equals(paper.getAbstractHash(), summarizedAbstractHash);
    }
}
