package kr.suhsaechan.secbrief.application.admin.story;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.story.ArticleStory;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryCheckRepository;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryWriter;
import kr.suhsaechan.secbrief.advisory.story.proposal.StoryProposal;
import kr.suhsaechan.secbrief.advisory.story.proposal.StoryProposalHandler;
import kr.suhsaechan.secbrief.application.story.ArticleStoryClusterService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 묶음 관리자 처리 6개: 후보 묶기·무시(처리기), 기사 나누기, 묶음 합치기, 대표 바꾸기, 판정 다시 하기 (감사 기록은 컨트롤러)
 */
@Service
@RequiredArgsConstructor
public class AdminStoryService {

    private final StoryProposalHandler storyProposalHandler;
    private final ArticleStoryWriter articleStoryWriter;
    private final ArticleStoryCheckRepository articleStoryCheckRepository;
    private final Clock clock;

    public ArticleStory approveProposal(long proposalId) {
        return storyProposalHandler.approve(proposalId, clock.instant());
    }

    public StoryProposal ignoreProposal(long proposalId) {
        return storyProposalHandler.ignore(proposalId, clock.instant());
    }

    /** 기사 1건 나누기: 남은 묶음 (1건만 남아 지웠으면 빈 값) */
    public Optional<ArticleStory> splitArticle(long articleId) {
        return articleStoryWriter.split(articleId, clock.instant());
    }

    public ArticleStory mergeStories(long sourceStoryId, long targetStoryId) {
        return articleStoryWriter.merge(sourceStoryId, targetStoryId);
    }

    public ArticleStory changeLead(long storyId, long leadArticleId) {
        return articleStoryWriter.changeLead(storyId, leadArticleId);
    }

    /** 판정 다시 하기: 최근 14일 묶이지 않은 기사의 판정 표시를 지움 (다음 묶기 틱부터 지금 기준 값으로), 반환은 지운 수 */
    @Transactional
    public int requestRecheck() {
        Instant publishedSince = clock.instant().minus(ArticleStoryClusterService.CLUSTER_LOOKBACK);
        return articleStoryCheckRepository.deleteUngroupedChecksPublishedSince(publishedSince);
    }
}
