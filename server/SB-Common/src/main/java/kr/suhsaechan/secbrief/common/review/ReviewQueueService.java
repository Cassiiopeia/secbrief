package kr.suhsaechan.secbrief.common.review;

import java.time.Clock;
import java.time.Instant;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 검토 후보 처리 1건 (모든 종류 공통): 대기 확인(행 잠금) > 동작 찾기 > 무시(종류의 기한) 또는 처리기 실행 > 결과 표시 > 처리 기록 > 감사(커밋 뒤)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewQueueService {

    private final ReviewItemRepository reviewItemRepository;
    private final ReviewKindRepository reviewKindRepository;
    private final ReviewActionLogRepository reviewActionLogRepository;
    private final ReviewKindHandlerRegistry reviewKindHandlerRegistry;
    private final AdminAuditService adminAuditService;
    private final Clock clock;

    @Transactional
    public ReviewProcessOutcome process(long itemId, String actionCode, ReviewActionInput input, String actor) {
        ReviewItem reviewItem = findPendingForUpdate(itemId);
        ReviewKindHandler handler = reviewKindHandlerRegistry.find(reviewItem.getKindCode())
                .orElseThrow(() -> new CustomException(ErrorCode.REVIEW_ACTION_NOT_FOUND));
        ReviewAction action = handler.getActions().stream().filter(candidate -> candidate.code().equals(actionCode))
                .findFirst().orElseThrow(() -> new CustomException(ErrorCode.REVIEW_ACTION_NOT_FOUND));
        ReviewKind kind = reviewKindRepository.findByCode(reviewItem.getKindCode())
                .orElseThrow(() -> new CustomException(ErrorCode.REVIEW_ACTION_NOT_FOUND));
        Instant now = clock.instant();

        ReviewActionResult actionResult = action.isIgnore()
                ? ignore(reviewItem, action, handler, kind, actor, now)
                : resolve(reviewItem, action, handler, input == null ? ReviewActionInput.empty() : input, actor, now);
        reviewActionLogRepository.save(ReviewActionLog.create(itemId, reviewItem.getKindCode(), action.code(), actor,
                actionResult.resolvedTarget(), actionResult.detail(), now));
        recordAuditAfterCommit(actor, action, itemId, actionResult.detail());
        log.info("[review queue] processed : kind={}, itemId={}, action={}", reviewItem.getKindCode(), itemId, action.code());
        return new ReviewProcessOutcome(itemId, reviewItem.getKindCode(), action, actionResult);
    }

    private ReviewItem findPendingForUpdate(long itemId) {
        ReviewItem reviewItem = reviewItemRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new CustomException(ErrorCode.REVIEW_ITEM_NOT_FOUND));
        if (!reviewItem.isPending()) {
            throw new CustomException(ErrorCode.REVIEW_ITEM_ALREADY_RESOLVED);
        }
        return reviewItem;
    }

    // 무시: 기한 = 지금 + 종류의 무시 기한 (없으면 영구)
    private static ReviewActionResult ignore(ReviewItem reviewItem, ReviewAction action, ReviewKindHandler handler, ReviewKind kind,
                                             String actor, Instant now) {
        Instant ignoredUntil = kind.findIgnoreDuration().map(now::plus).orElse(null);
        reviewItem.ignore(action.code(), actor, now, ignoredUntil);
        String message = ReviewMessageTemplate.fill(action.ignoredMessage(), reviewItem.getDisplayName(), reviewItem.getEvidenceCount(),
                kind.getIgnoreDays());
        return new ReviewActionResult(null, message, handler.toIgnoreDetail(reviewItem));
    }

    private static ReviewActionResult resolve(ReviewItem reviewItem, ReviewAction action, ReviewKindHandler handler,
                                              ReviewActionInput input, String actor, Instant now) {
        for (ReviewActionField field : action.fields()) {
            if (field.isRequired() && input.find(field.name()) == null) {
                throw new CustomException(ErrorCode.REVIEW_ACTION_INPUT_REQUIRED);
            }
        }
        ReviewActionResult actionResult = handler.handle(reviewItem, action, input);
        reviewItem.resolve(action.code(), actionResult.resolvedTarget(), actor, now);
        return actionResult;
    }

    // 감사는 본 작업이 커밋된 뒤 (롤백된 처리를 기록하지 않게)
    private void recordAuditAfterCommit(String actor, ReviewAction action, long itemId, String detail) {
        if (action.auditAction() == null) {
            return;
        }
        Runnable recordAudit = () -> adminAuditService.record(actor, action.auditAction(), String.valueOf(itemId), detail);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            recordAudit.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                recordAudit.run();
            }
        });
    }
}
