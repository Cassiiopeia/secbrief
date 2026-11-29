package kr.suhsaechan.secbrief.advisory.story.proposal;

import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.story.ArticleStory;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryMemberRepository;
import kr.suhsaechan.secbrief.advisory.story.ArticleStorySeparation;
import kr.suhsaechan.secbrief.advisory.story.ArticleStorySeparationRepository;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryWriter;
import kr.suhsaechan.secbrief.advisory.story.StoryJoinSource;
import kr.suhsaechan.secbrief.advisory.story.StoryMatch;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchLevel;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchReason;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 묶음 후보 처리기 2개 동작: 묶기(두 기사를 한 묶음 > 같은 묶음이 된 다른 대기 후보 MERGED), 무시(다시 묶지 않을 쌍 기록)
 * 저장·화면과 분리 (공통 검토 큐 #168 틀에 이 처리기만 붙임), 감사 기록은 부르는 쪽
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StoryProposalHandler {

    // 관리자가 묶은 쌍 점수 (match_score 열, CVE 일치와 같은 1.000)
    private static final double ADMIN_MATCH_SCORE = 1.0;

    private final StoryProposalRepository storyProposalRepository;
    private final ArticleStoryWriter articleStoryWriter;
    private final ArticleStoryMemberRepository articleStoryMemberRepository;
    private final ArticleStorySeparationRepository articleStorySeparationRepository;

    /** 묶기: 반환은 결과 묶음 */
    @Transactional
    public ArticleStory approve(long proposalId, Instant now) {
        StoryProposal proposal = findPending(proposalId);
        ArticleStory story = articleStoryWriter.join(proposal.getSubjectArticleId(), proposal.getTargetArticleId(),
                new StoryMatch(StoryMatchLevel.AUTO, StoryMatchReason.ADMIN, ADMIN_MATCH_SCORE), StoryJoinSource.ADMIN, now);
        proposal.approve(story.getId(), now);
        storyProposalRepository.flush();
        int mergedProposalCount = articleStoryMemberRepository.resolveProposalsAlreadyInSameStory(now);
        log.info("[story proposal] approved : proposal={}, story={}, alsoMerged={}", proposalId, story.getId(), mergedProposalCount);
        return story;
    }

    /** 무시: 같은 쌍은 다시 후보로도 자동 묶음으로도 올리지 않음 */
    @Transactional
    public StoryProposal ignore(long proposalId, Instant now) {
        StoryProposal proposal = findPending(proposalId);
        proposal.ignore(now);
        articleStorySeparationRepository.save(ArticleStorySeparation.ofIgnored(proposal.getSubjectArticleId(),
                proposal.getTargetArticleId(), now));
        log.info("[story proposal] ignored : proposal={}", proposalId);
        return proposal;
    }

    private StoryProposal findPending(long proposalId) {
        StoryProposal proposal = storyProposalRepository.findById(proposalId)
                .orElseThrow(() -> new CustomException(ErrorCode.STORY_PROPOSAL_NOT_FOUND));
        if (!proposal.isPending()) {
            throw new CustomException(ErrorCode.STORY_PROPOSAL_ALREADY_RESOLVED);
        }
        return proposal;
    }
}
