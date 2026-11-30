package kr.suhsaechan.secbrief.advisory.story;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.story.StoryLeadPolicy.StoryLeadCandidate;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 묶음 구성 바꾸기 단일 지점: 묶기(새 묶음·합류·두 묶음 합침), 나누기(다시 묶지 않을 쌍 기록), 묶음 합치기, 대표 지정
 * 바꾼 뒤 기사 수·기간·대표를 다시 계산 (1건만 남으면 묶음을 지움), 묶기 틱·관리자 처리 공통
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ArticleStoryWriter {

    // 묶음 최소 기사 수 (1건만 남으면 묶음이 아님)
    static final int MINIMUM_STORY_ARTICLE_COUNT = 2;

    private final ArticleStoryRepository articleStoryRepository;
    private final ArticleStoryMemberRepository articleStoryMemberRepository;
    private final ArticleStorySeparationRepository articleStorySeparationRepository;
    private final ArticleRepository articleRepository;

    /**
     * 두 기사를 한 묶음으로: 둘 다 없음 > 새 묶음 / 한쪽만 > 그 묶음에 합류 / 서로 다른 묶음 > 큰 묶음으로 합침
     * 반환: 결과 묶음
     */
    @Transactional
    public ArticleStory join(long articleId, long partnerArticleId, StoryMatch match, StoryJoinSource joinSource, Instant now) {
        Optional<ArticleStoryMember> articleMember = articleStoryMemberRepository.findById(articleId);
        Optional<ArticleStoryMember> partnerMember = articleStoryMemberRepository.findById(partnerArticleId);
        // 관리자가 묶으면 예전에 나눈·무시한 기록을 지움 (다음 판정이 다시 막지 않게)
        if (joinSource == StoryJoinSource.ADMIN) {
            articleStorySeparationRepository.deleteById(ArticleStorySeparationId.of(articleId, partnerArticleId));
        }
        if (articleMember.isPresent() && partnerMember.isPresent()) {
            long articleStoryId = articleMember.get().getStoryId();
            long partnerStoryId = partnerMember.get().getStoryId();
            return articleStoryId == partnerStoryId
                    ? findStory(articleStoryId)
                    : mergeIntoLarger(articleStoryId, partnerStoryId);
        }
        if (partnerMember.isPresent()) {
            return addMember(findStory(partnerMember.get().getStoryId()), articleId, match, joinSource, now);
        }
        if (articleMember.isPresent()) {
            return addMember(findStory(articleMember.get().getStoryId()), partnerArticleId, match, joinSource, now);
        }
        ArticleStory story = articleStoryRepository.save(ArticleStory.create(partnerArticleId, now, now));
        articleStoryMemberRepository.save(ArticleStoryMember.create(partnerArticleId, story.getId(), StoryMatchReason.FIRST,
                match.score(), joinSource, now));
        return addMember(story, articleId, match, joinSource, now);
    }

    /**
     * 기사 1건을 묶음에서 빼기 (관리자 나누기): 남은 기사들과 다시 묶지 않을 쌍 기록 > 1건만 남으면 묶음 삭제
     * 반환: 남은 묶음 (지웠으면 빈 값)
     */
    @Transactional
    public Optional<ArticleStory> split(long articleId, Instant now) {
        ArticleStoryMember splitMember = articleStoryMemberRepository.findById(articleId)
                .orElseThrow(() -> new CustomException(ErrorCode.STORY_MEMBER_NOT_FOUND));
        ArticleStory story = findStory(splitMember.getStoryId());
        List<ArticleStoryMember> remainingMembers = articleStoryMemberRepository.findAllByStoryId(story.getId()).stream()
                .filter(member -> member.getArticleId() != articleId)
                .toList();
        // 다시 묶지 않을 쌍 (나간 기사 <-> 남은 기사 전부, 자동으로 묶였던 쌍인지 함께)
        for (ArticleStoryMember remainingMember : remainingMembers) {
            boolean isAutoJoinedPair = splitMember.isAutoJoined() && remainingMember.isAutoJoined();
            articleStorySeparationRepository.save(ArticleStorySeparation.ofSplit(articleId, remainingMember.getArticleId(),
                    isAutoJoinedPair, now));
        }
        articleStoryMemberRepository.delete(splitMember);
        log.info("[article story] split : story={}, article={}, remaining={}", story.getId(), articleId, remainingMembers.size());
        return refreshOrDelete(story, remainingMembers);
    }

    /** 묶음 합치기 (관리자): 옮길 묶음의 기사를 대상 묶음으로 > 옮길 묶음 삭제 */
    @Transactional
    public ArticleStory merge(long sourceStoryId, long targetStoryId) {
        if (sourceStoryId == targetStoryId) {
            throw new CustomException(ErrorCode.STORY_MERGE_TARGET_INVALID);
        }
        ArticleStory sourceStory = findStory(sourceStoryId);
        ArticleStory targetStory = findStory(targetStoryId);
        List<ArticleStoryMember> movedMembers = articleStoryMemberRepository.findAllByStoryId(sourceStory.getId());
        movedMembers.forEach(member -> member.moveTo(targetStory.getId()));
        articleStoryMemberRepository.flush();
        articleStoryRepository.delete(sourceStory);
        log.info("[article story] merged : source={}, target={}, moved={}", sourceStoryId, targetStoryId, movedMembers.size());
        return refresh(targetStory);
    }

    /** 대표 지정 (관리자): 묶음의 기사만, 이후 자동으로 바꾸지 않음 */
    @Transactional
    public ArticleStory changeLead(long storyId, long leadArticleId) {
        ArticleStory story = findStory(storyId);
        boolean isMember = articleStoryMemberRepository.findById(leadArticleId)
                .map(member -> member.getStoryId().equals(story.getId()))
                .orElse(false);
        if (!isMember) {
            throw new CustomException(ErrorCode.STORY_MEMBER_NOT_FOUND);
        }
        story.fixLead(leadArticleId);
        return story;
    }

    private ArticleStory addMember(ArticleStory story, long articleId, StoryMatch match, StoryJoinSource joinSource,
                                   Instant now) {
        StoryMatchReason reason = joinSource == StoryJoinSource.ADMIN ? StoryMatchReason.ADMIN : match.reason();
        articleStoryMemberRepository.save(ArticleStoryMember.create(articleId, story.getId(), reason, match.score(),
                joinSource, now));
        return refresh(story);
    }

    // 서로 다른 두 묶음: 기사 많은 쪽으로 (같으면 먼저 만든 쪽)
    private ArticleStory mergeIntoLarger(long firstStoryId, long secondStoryId) {
        ArticleStory firstStory = findStory(firstStoryId);
        ArticleStory secondStory = findStory(secondStoryId);
        boolean isFirstLarger = firstStory.getArticleCount() > secondStory.getArticleCount()
                || (firstStory.getArticleCount() == secondStory.getArticleCount() && firstStoryId < secondStoryId);
        return isFirstLarger ? merge(secondStoryId, firstStoryId) : merge(firstStoryId, secondStoryId);
    }

    private ArticleStory refresh(ArticleStory story) {
        return refreshOrDelete(story, articleStoryMemberRepository.findAllByStoryId(story.getId()))
                .orElseThrow(() -> new CustomException(ErrorCode.STORY_NOT_FOUND));
    }

    // 구성원으로 기사 수·기간·대표 다시 계산, 2건 미만이면 남은 구성원과 묶음 삭제
    private Optional<ArticleStory> refreshOrDelete(ArticleStory story, List<ArticleStoryMember> members) {
        if (members.size() < MINIMUM_STORY_ARTICLE_COUNT) {
            articleStoryMemberRepository.deleteAll(members);
            articleStoryMemberRepository.flush();
            articleStoryRepository.delete(story);
            log.info("[article story] deleted : story={}, remaining={}", story.getId(), members.size());
            return Optional.empty();
        }
        List<Article> articles = articleRepository.findAllById(members.stream().map(ArticleStoryMember::getArticleId).toList());
        Instant firstPublishedAt = articles.stream().map(Article::getPublishedAt).min(Comparator.naturalOrder()).orElseThrow();
        Instant lastPublishedAt = articles.stream().map(Article::getPublishedAt).max(Comparator.naturalOrder()).orElseThrow();
        long automaticLeadArticleId = StoryLeadPolicy.chooseLeadArticleId(articles.stream()
                .map(article -> new StoryLeadCandidate(article.getId(), article.getKind(),
                        article.getSummaryState().hasBrief(), article.getPublishedAt()))
                .toList());
        boolean isLeadStillMember = articles.stream().anyMatch(article -> article.getId().equals(story.getLeadArticleId()));
        story.refresh(articles.size(), firstPublishedAt, lastPublishedAt, automaticLeadArticleId, isLeadStillMember);
        return Optional.of(articleStoryRepository.save(story));
    }

    private ArticleStory findStory(long storyId) {
        return articleStoryRepository.findById(storyId).orElseThrow(() -> new CustomException(ErrorCode.STORY_NOT_FOUND));
    }
}
