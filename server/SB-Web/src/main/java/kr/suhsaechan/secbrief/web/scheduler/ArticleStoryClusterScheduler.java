package kr.suhsaechan.secbrief.web.scheduler;

import kr.suhsaechan.secbrief.application.story.ArticleStoryClusterService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 같은 사건 묶기 틱 (#163): 5분마다 판정 전 기사 묶기·후보 올리기 (관리자 설정으로 끄면 쉼)
 * secbrief.story.enabled=false 면 빈을 만들지 않음 (테스트)
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "secbrief.story.enabled", havingValue = "true", matchIfMissing = true)
public class ArticleStoryClusterScheduler {

    private final ArticleStoryClusterService articleStoryClusterService;

    @Scheduled(fixedDelayString = "${secbrief.story.tick-milliseconds}",
            initialDelayString = "${secbrief.story.initial-delay-milliseconds}")
    public void clusterPendingArticles() {
        articleStoryClusterService.clusterPendingArticles();
    }
}
