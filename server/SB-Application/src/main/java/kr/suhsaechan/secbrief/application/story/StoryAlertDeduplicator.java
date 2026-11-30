package kr.suhsaechan.secbrief.application.story;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryMember;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 같은 묶음 알림 중복 판정 값 읽기 (알림 틱 한 곳에서 부름, #163): 후보 기사의 묶음 + 형제가 실린 알림함 기록(7일 안)
 * 읽기가 실패하면 빼지 않음 (알림 누락보다 중복이 나음)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StoryAlertDeduplicator {

    // 형제 알림을 찾는 기간 (묶음 기간 7일과 같음)
    static final Duration NOTIFIED_SIBLING_LOOKBACK = Duration.ofDays(7);

    private final ArticleStoryMemberRepository articleStoryMemberRepository;

    public StoryAlertDuplicates load(Collection<Long> candidateArticleIds, Instant now) {
        if (candidateArticleIds.isEmpty()) {
            return StoryAlertDuplicates.none();
        }
        try {
            Map<Long, Long> storyIdByArticleId = new HashMap<>();
            for (ArticleStoryMember member : articleStoryMemberRepository.findAllByArticleIdIn(candidateArticleIds)) {
                storyIdByArticleId.put(member.getArticleId(), member.getStoryId());
            }
            if (storyIdByArticleId.isEmpty()) {
                return StoryAlertDuplicates.none();
            }
            Set<Long> sharedNotifiedStoryIds = new HashSet<>();
            Map<Long, Set<Long>> notifiedStoryIdsByDeviceId = new HashMap<>();
            for (Object[] notifiedRow : articleStoryMemberRepository.findNotifiedSiblingRows(storyIdByArticleId.keySet(),
                    now.minus(NOTIFIED_SIBLING_LOOKBACK))) {
                long storyId = ((Number) notifiedRow[1]).longValue();
                if (notifiedRow[2] == null) {
                    sharedNotifiedStoryIds.add(storyId);
                } else {
                    notifiedStoryIdsByDeviceId.computeIfAbsent(((Number) notifiedRow[2]).longValue(), deviceId -> new HashSet<>())
                            .add(storyId);
                }
            }
            return new StoryAlertDuplicates(storyIdByArticleId, sharedNotifiedStoryIds, notifiedStoryIdsByDeviceId);
        } catch (RuntimeException exception) {
            log.warn("[urgent alert] story lookup failed 500 : {}", exception.getClass().getSimpleName());
            return StoryAlertDuplicates.none();
        }
    }
}
