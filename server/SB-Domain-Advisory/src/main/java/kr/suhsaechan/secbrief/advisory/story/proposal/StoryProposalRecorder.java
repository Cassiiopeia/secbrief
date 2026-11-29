package kr.suhsaechan.secbrief.advisory.story.proposal;

import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.story.StoryMatch;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 후보 1건 기록: 같은 쌍 후보가 있으면 본 때만 갱신(상태 그대로, 무시한 후보는 다시 올리지 않음), 없으면 새 대기 후보 + 근거 기사 2건
 * 묶지 않기로 한 쌍인지는 부르는 쪽이 먼저 확인 (ArticleStoryClusterService)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StoryProposalRecorder {

    private final StoryProposalRepository storyProposalRepository;

    /** 호출부 트랜잭션 안 (묶기 틱) */
    @Transactional
    public StoryProposal record(long subjectArticleId, long targetArticleId, StoryMatch match, Instant seenAt) {
        StoryProposal proposal = storyProposalRepository.findBySubjectArticleIdAndTargetArticleId(subjectArticleId, targetArticleId)
                .orElseGet(() -> {
                    log.info("[story proposal] created : subject={}, target={}, reason={}, score={}",
                            subjectArticleId, targetArticleId, match.reason(), match.score());
                    return storyProposalRepository.save(StoryProposal.create(subjectArticleId, targetArticleId,
                            match.reason(), match.score(), seenAt));
                });
        proposal.markSeen(seenAt);
        storyProposalRepository.linkArticle(proposal.getId(), subjectArticleId, seenAt);
        storyProposalRepository.linkArticle(proposal.getId(), targetArticleId, seenAt);
        return proposal;
    }
}
