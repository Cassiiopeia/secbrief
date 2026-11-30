package kr.suhsaechan.secbrief.application.story;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/**
 * 같은 묶음 알림 중복 판정: 공통 기록 거르기, 기기별 (공통 기록·기기 기록·이번 틱 먼저 고른 기사)
 */
class StoryAlertDuplicatesTest {

    // 기사 1·2 묶음 10, 기사 3 묶음 20, 기사 4 묶음 없음
    private static final Map<Long, Long> STORY_ID_BY_ARTICLE_ID = Map.of(1L, 10L, 2L, 10L, 3L, 20L);

    @Test
    void sharedRecordKeepsFirstArticlePerStoryAndSkipsAlreadyNotifiedStory() {
        StoryAlertDuplicates duplicates = new StoryAlertDuplicates(STORY_ID_BY_ARTICLE_ID, Set.of(20L), Map.of());

        assertThat(duplicates.filterShared(List.of(1L, 2L, 3L, 4L), Function.identity())).containsExactly(1L, 4L);
        assertThat(StoryAlertDuplicates.none().filterShared(List.of(1L, 2L), Function.identity())).containsExactly(1L, 2L);
    }

    @Test
    void deviceSkipsStoryItAlreadyReceivedOrSelectedThisTick() {
        StoryAlertDuplicates duplicates = new StoryAlertDuplicates(STORY_ID_BY_ARTICLE_ID, Set.of(), Map.of(7L, Set.of(20L)));
        Set<Long> deviceSelectedStoryIds = new HashSet<>();

        assertThat(duplicates.isDuplicateForDevice(1L, 7L, deviceSelectedStoryIds)).isFalse();
        assertThat(duplicates.isDuplicateForDevice(2L, 7L, deviceSelectedStoryIds)).isTrue();
        assertThat(duplicates.isDuplicateForDevice(3L, 7L, deviceSelectedStoryIds)).isTrue();
        assertThat(duplicates.isDuplicateForDevice(4L, 7L, deviceSelectedStoryIds)).isFalse();
        // 다른 기기는 기기 기록이 없어 묶음 20 을 받음
        assertThat(duplicates.isDuplicateForDevice(3L, 8L, new HashSet<>())).isFalse();
    }
}
