package kr.suhsaechan.secbrief.application.admin.paper;

import java.time.Clock;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperRepository;
import kr.suhsaechan.secbrief.advisory.paper.PaperTopic;
import kr.suhsaechan.secbrief.advisory.paper.PaperTopicRepository;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.application.paper.PaperSummaryReviewTarget;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 논문 관리 (#193): 숫자 카드, 조건 목록, 상세(초록 원문 제외), 다시 요약·숨기기·분야 바꾸기
 * 바꾼 내용은 감사 기록 (대상 = 논문 id)
 */
@Service
@RequiredArgsConstructor
public class AdminPaperService {

    // 목록 한 쪽 건수
    public static final int PAPER_PAGE_SIZE = 20;

    private final PaperRepository paperRepository;
    private final PaperTopicRepository paperTopicRepository;
    private final AdminPaperQueryRepository adminPaperQueryRepository;
    private final AdminAuditService adminAuditService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AdminPaperOverview loadOverview() {
        return adminPaperQueryRepository.loadOverview(SeoulCalendar.startOfToday(clock.instant()),
                PaperSummaryReviewTarget.KIND_CODE);
    }

    /** 조건 목록 1쪽 (쪽 번호는 1부터) */
    @Transactional(readOnly = true)
    public Page<AdminPaperRow> findPapers(AdminPaperSearch search) {
        List<AdminPaperRow> rows = adminPaperQueryRepository.findRows(search, PAPER_PAGE_SIZE);
        long totalCount = adminPaperQueryRepository.countRows(search);
        return new PageImpl<>(rows, PageRequest.of(search.pageNumber() - 1, PAPER_PAGE_SIZE), totalCount);
    }

    /** 상세: 없으면 RESOURCE_NOT_FOUND */
    @Transactional(readOnly = true)
    public AdminPaperDetail findDetail(long paperId) {
        Paper paper = paperRepository.findById(paperId).orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
        String topicName = paper.getTopicCode() == null ? null
                : paperTopicRepository.findByCode(paper.getTopicCode()).map(PaperTopic::getName).orElse(paper.getTopicCode());
        return AdminPaperDetail.of(paper, topicName);
    }

    /** 다시 요약: 초록이 남아 있을 때만 대기로 (없으면 PAPER_ABSTRACT_NOT_AVAILABLE) */
    @Transactional
    public Paper requestResummary(long paperId, String adminUsername) {
        Paper paper = findPaperForUpdate(paperId);
        if (!paper.requestResummary()) {
            throw new CustomException(ErrorCode.PAPER_ABSTRACT_NOT_AVAILABLE);
        }
        adminAuditService.record(adminUsername, AdminAuditAction.PAPER_SUMMARY_RETRY, String.valueOf(paperId),
                "status=PENDING");
        return paper;
    }

    /** 숨기기·다시 보이기 */
    @Transactional
    public Paper changeVisibility(long paperId, boolean isHidden, String adminUsername) {
        Paper paper = findPaperForUpdate(paperId);
        if (isHidden) {
            paper.hide(clock.instant());
        } else {
            paper.show();
        }
        adminAuditService.record(adminUsername, isHidden ? AdminAuditAction.PAPER_HIDE : AdminAuditAction.PAPER_SHOW,
                String.valueOf(paperId), "hidden=" + isHidden);
        return paper;
    }

    /** 분야 바꾸기: 있는 분야만 (없으면 PAPER_TOPIC_NOT_FOUND), 이후 AI 가 덮지 않음 */
    @Transactional
    public PaperTopic changeTopic(long paperId, String topicCode, String adminUsername) {
        PaperTopic topic = paperTopicRepository.findByCode(topicCode == null ? "" : topicCode.trim())
                .orElseThrow(() -> new CustomException(ErrorCode.PAPER_TOPIC_NOT_FOUND));
        Paper paper = findPaperForUpdate(paperId);
        String previousTopicCode = paper.getTopicCode();
        paper.changeTopicByAdmin(topic.getCode());
        adminAuditService.record(adminUsername, AdminAuditAction.PAPER_TOPIC_CHANGE, String.valueOf(paperId),
                "topic=" + previousTopicCode + " -> " + topic.getCode());
        return topic;
    }

    private Paper findPaperForUpdate(long paperId) {
        return paperRepository.findByIdForUpdate(paperId)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
    }
}
