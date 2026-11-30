package kr.suhsaechan.secbrief.common.review.query;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.common.review.ReviewAction;
import kr.suhsaechan.secbrief.common.review.ReviewActionLog;
import kr.suhsaechan.secbrief.common.review.ReviewKindHandler;
import kr.suhsaechan.secbrief.common.review.ReviewKindHandlerRegistry;
import kr.suhsaechan.secbrief.common.review.ReviewMessageTemplate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 검토 큐 화면 값 조립 (모든 종류 공통): 종류 현황, 대기 목록 + 처리 메뉴(처리기 동작·기본값·확인 문구), 처리한 목록 + 결과 이름, 처리 기록
 * 처리기 동작 목록은 요청마다 종류당 1번 (선택지가 최신)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewQueueQueryService {

    // 다시 올림 동작 이름 (처리기 동작 밖)
    private static final String REOPEN_ACTION_LABEL = "다시 대기";

    private final ReviewQueueQueryRepository reviewQueueQueryRepository;
    private final ReviewKindHandlerRegistry reviewKindHandlerRegistry;

    /** 켜진 종류 현황 + 합계 */
    public ReviewQueueOverview loadOverview() {
        List<ReviewKindSummary> enabledSummaries = reviewQueueQueryRepository.loadKindSummaries().stream()
                .filter(ReviewKindSummary::isEnabled).toList();
        return new ReviewQueueOverview(enabledSummaries,
                enabledSummaries.stream().mapToLong(ReviewKindSummary::pendingCount).sum(),
                enabledSummaries.stream().mapToLong(ReviewKindSummary::recommendedCount).sum());
    }

    /** 종류 1개 현황 (켜짐과 상관없이) */
    public Optional<ReviewKindSummary> findKindSummary(String kindCode) {
        return reviewQueueQueryRepository.loadKindSummaries().stream()
                .filter(summary -> summary.code().equals(kindCode)).findFirst();
    }

    /** 종류 여러 개 현황 (주어진 순서) */
    public List<ReviewKindSummary> loadKindSummaries(Collection<String> kindCodes) {
        Map<String, ReviewKindSummary> summaryByCode = reviewQueueQueryRepository.loadKindSummaries().stream()
                .collect(Collectors.toMap(ReviewKindSummary::code, Function.identity()));
        return kindCodes.stream().map(summaryByCode::get).filter(Objects::nonNull).toList();
    }

    /** 대기 대상 + 처리 메뉴 */
    public List<ReviewItemView> loadPendingItemViews(Collection<String> kindCodes, int limit) {
        Map<String, Optional<ReviewKindHandler>> handlerByKindCode = new HashMap<>();
        Map<String, List<ReviewAction>> actionsByKindCode = new HashMap<>();
        return reviewQueueQueryRepository.loadPendingItems(kindCodes, limit).stream().map(row -> {
            Optional<ReviewKindHandler> handler = handlerByKindCode.computeIfAbsent(row.kindCode(), reviewKindHandlerRegistry::find);
            List<ReviewAction> actions = actionsByKindCode.computeIfAbsent(row.kindCode(),
                    kindCode -> handler.map(ReviewKindHandler::getActions).orElse(List.of()));
            return new ReviewItemView(row, handler.map(found -> found.toOriginLabel(row.origin())).orElse(null), null,
                    handler.map(found -> toActionViews(row, actions, found)).orElse(List.of()),
                    handler.map(found -> found.toDetailPath(row)).orElse(null));
        }).toList();
    }

    /** 처리·무시한 대상 + 결과 이름 */
    public List<ReviewItemView> loadResolvedItemViews(Collection<String> kindCodes, int limit) {
        Map<String, Map<String, ReviewAction>> actionByCodeByKind = new HashMap<>();
        return reviewQueueQueryRepository.loadResolvedItems(kindCodes, limit).stream().map(row -> {
            Optional<ReviewKindHandler> handler = reviewKindHandlerRegistry.find(row.kindCode());
            ReviewAction action = actionByCodeByKind.computeIfAbsent(row.kindCode(), kindCode -> toActionByCode(handler))
                    .get(row.resolutionAction());
            return new ReviewItemView(row, handler.map(found -> found.toOriginLabel(row.origin())).orElse(null),
                    action == null ? row.resolutionAction() : action.resultLabel(), List.of(),
                    handler.map(found -> found.toDetailPath(row)).orElse(null));
        }).toList();
    }

    /** 처리 기록 + 동작 이름 */
    public List<ReviewActionLogRow> loadActionLogs(Collection<String> kindCodes, int limit) {
        Map<String, Map<String, ReviewAction>> actionByCodeByKind = new HashMap<>();
        return reviewQueueQueryRepository.loadActionLogs(kindCodes, limit).stream().map(logRow -> {
            if (ReviewActionLog.REOPEN_ACTION.equals(logRow.action())) {
                return logRow.withActionLabel(REOPEN_ACTION_LABEL);
            }
            ReviewAction action = actionByCodeByKind.computeIfAbsent(logRow.kindCode(),
                    kindCode -> toActionByCode(reviewKindHandlerRegistry.find(kindCode))).get(logRow.action());
            return logRow.withActionLabel(action == null ? logRow.action() : action.resultLabel());
        }).toList();
    }

    private static List<ReviewActionView> toActionViews(ReviewItemRow row, List<ReviewAction> actions, ReviewKindHandler handler) {
        Map<String, String> defaultValueByName = handler.toDefaultValues(row);
        return actions.stream().map(action -> new ReviewActionView(action,
                ReviewMessageTemplate.fill(action.confirmMessage(), row.displayName(), row.evidenceCount(), row.kindIgnoreDays()),
                action.fields().stream().map(field -> new ReviewFieldView(field, defaultValueByName.get(field.name()))).toList()))
                .toList();
    }

    private static Map<String, ReviewAction> toActionByCode(Optional<ReviewKindHandler> handler) {
        return handler.map(found -> found.getActions().stream()
                        .collect(Collectors.toMap(ReviewAction::code, Function.identity(), (first, second) -> first)))
                .orElse(Map.of());
    }
}
