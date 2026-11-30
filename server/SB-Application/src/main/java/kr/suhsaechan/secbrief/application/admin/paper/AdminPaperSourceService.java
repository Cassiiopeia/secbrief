package kr.suhsaechan.secbrief.application.admin.paper;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.constant.PaperAbstractUse;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.admin.label.AdminDisplayLabels;
import kr.suhsaechan.secbrief.application.admin.source.AdminSourceFailure;
import kr.suhsaechan.secbrief.application.admin.source.AdminSourceFailureQueryRepository;
import kr.suhsaechan.secbrief.application.paper.PaperCollectService;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 논문 출처 표 (#193): kind PAPER 출처마다 수집 상태·최근 실패·논문 수·빠진 설정·초록 사용 범위 (켜기·주기는 출처 관리 화면)
 */
@Service
@RequiredArgsConstructor
public class AdminPaperSourceService {

    private static final String SOURCE_ID_FIELD = "id";

    private final SourceRepository sourceRepository;
    private final AdminSourceFailureQueryRepository adminSourceFailureQueryRepository;
    private final AdminPaperQueryRepository adminPaperQueryRepository;
    private final PaperCollectService paperCollectService;
    private final AdminAuditService adminAuditService;

    @Transactional(readOnly = true)
    public List<AdminPaperSourceRow> findPaperSources() {
        Map<Long, AdminSourceFailure> latestFailureBySourceId = adminSourceFailureQueryRepository.findLatestFailures().stream()
                .collect(Collectors.toMap(AdminSourceFailure::sourceId, Function.identity()));
        Map<Long, Long> paperCountBySourceId = adminPaperQueryRepository.countPapersBySourceId();
        return sourceRepository.findAll(Sort.by(SOURCE_ID_FIELD)).stream()
                .filter(Source::isPaperSource)
                .map(source -> toRow(source, latestFailureBySourceId.get(source.getId()),
                        paperCountBySourceId.getOrDefault(source.getId(), 0L)))
                .toList();
    }

    private AdminPaperSourceRow toRow(Source source, AdminSourceFailure latestFailure, long paperCount) {
        return new AdminPaperSourceRow(source.getId(), source.getCode(), source.getDisplayName(), source.isEnabled(),
                source.getIntervalMinutes(), source.getLastCollectedAt(), source.getLastStatus(),
                AdminDisplayLabels.ofCollectStatus(source.getLastStatus()),
                latestFailure == null ? null : latestFailure.toReason(),
                latestFailure == null ? null : latestFailure.failedAt(), paperCount,
                paperCollectService.findMissingSetting(source).orElse(null), source.toPaperAbstractUse());
    }

    /** 초록 사용 범위 바꾸기: 논문 출처만 (없으면 RESOURCE_NOT_FOUND), 모르는 값은 VALIDATION_ERROR. 다음 수집부터 적용 */
    @Transactional
    public Source changePaperAbstractUse(long sourceId, String paperAbstractUseName, String adminUsername) {
        PaperAbstractUse paperAbstractUse = toPaperAbstractUse(paperAbstractUseName);
        Source source = sourceRepository.findById(sourceId)
                .filter(Source::isPaperSource)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
        PaperAbstractUse previousAbstractUse = source.toPaperAbstractUse();
        source.changePaperAbstractUse(paperAbstractUse);
        adminAuditService.record(adminUsername, AdminAuditAction.PAPER_SOURCE_ABSTRACT_USE_CHANGE, String.valueOf(sourceId),
                "abstractUse=" + previousAbstractUse + " -> " + paperAbstractUse);
        return source;
    }

    private static PaperAbstractUse toPaperAbstractUse(String paperAbstractUseName) {
        return Arrays.stream(PaperAbstractUse.values())
                .filter(paperAbstractUse -> paperAbstractUse.name().equals(paperAbstractUseName))
                .findFirst()
                .orElseThrow(() -> new CustomException(ErrorCode.VALIDATION_ERROR));
    }
}
