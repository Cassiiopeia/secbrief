package kr.suhsaechan.secbrief.common.review;

import java.time.Clock;
import java.time.Instant;
import kr.suhsaechan.secbrief.common.text.TextTruncation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 근거 기록 (모든 검토 큐의 유일한 쓰기 입구): 대상 upsert > 근거 upsert·근거 수 > 무시 기한이 지났으면 다시 대기 + 처리 기록
 * 처리한 대상·영구 무시 대상은 근거만 더함 (상태 그대로), 대상 키 정규화·잡음 거르기는 부르는 쪽
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReviewItemRecorder {

    private final ReviewSignalStore reviewSignalStore;
    private final ReviewActionLogRepository reviewActionLogRepository;
    private final Clock clock;

    /** 1건 (호출부 트랜잭션 안이면 함께), 반환은 대상 id */
    @Transactional
    public long record(ReviewSignal signal) {
        Instant now = clock.instant();
        long itemId = reviewSignalStore.upsertItem(signal,
                TextTruncation.truncateKeepingSurrogatePairs(signal.displayName().strip(), ReviewItem.MAXIMUM_DISPLAY_NAME_LENGTH),
                now);
        String sampleText = signal.evidence().sampleText() == null ? null
                : TextTruncation.truncateKeepingSurrogatePairs(signal.evidence().sampleText().strip(),
                ReviewEvidence.MAXIMUM_SAMPLE_TEXT_LENGTH);
        reviewSignalStore.addEvidence(itemId, signal.evidence(), sampleText, now);
        if (reviewSignalStore.reopenIfIgnoreExpired(itemId, now)) {
            reviewActionLogRepository.save(ReviewActionLog.create(itemId, signal.kindCode(), ReviewActionLog.REOPEN_ACTION,
                    ReviewActionLog.SYSTEM_ACTOR, null, "ignore expired", now));
            log.info("[review queue] reopened : kind={}, itemId={}", signal.kindCode(), itemId);
        }
        return itemId;
    }
}
