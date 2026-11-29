package kr.suhsaechan.secbrief.application.admin.story;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 묶음 화면 값 조립: 숫자(뉴스 30일 기준), 대기·처리한 후보, 최근 묶음 쪽, 최근 자동 묶음 표본
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminStoryQueryService {

    // 뉴스 중복 비율 구간
    static final Duration RECENT_WINDOW = Duration.ofDays(30);
    static final int PENDING_PROPOSAL_LIMIT = 100;
    static final int RESOLVED_PROPOSAL_LIMIT = 20;
    public static final int STORY_PAGE_SIZE = 20;
    // 정확도 표본 묶음 수 (현황 탭)
    static final int AUTO_SAMPLE_STORY_COUNT = 10;

    private final AdminStoryQueryRepository adminStoryQueryRepository;
    private final Clock clock;

    public AdminStorySummary loadSummary() {
        return adminStoryQueryRepository.loadSummary(clock.instant().minus(RECENT_WINDOW));
    }

    public List<AdminStoryProposalRow> loadPendingProposals() {
        return adminStoryQueryRepository.loadPendingProposals(PENDING_PROPOSAL_LIMIT);
    }

    public List<AdminStoryProposalRow> loadResolvedProposals() {
        return adminStoryQueryRepository.loadResolvedProposals(RESOLVED_PROPOSAL_LIMIT);
    }

    /** 최근 묶음 쪽 (page 0 부터, 음수는 0) */
    public List<AdminStoryRow> loadStories(int page) {
        return adminStoryQueryRepository.loadStories(Math.max(0, page), STORY_PAGE_SIZE);
    }

    public List<AdminStoryRow> loadRecentAutoStories() {
        return adminStoryQueryRepository.loadRecentAutoStories(AUTO_SAMPLE_STORY_COUNT);
    }
}
