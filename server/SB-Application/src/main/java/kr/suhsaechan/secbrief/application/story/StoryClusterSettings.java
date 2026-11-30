package kr.suhsaechan.secbrief.application.story;

import kr.suhsaechan.secbrief.advisory.story.StoryMatchThresholds;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 묶기 설정 읽기 (ConfigKey STORY_* 한 곳): 켜짐 여부, 기준 값 5개 (관리자가 바꾸면 30초 안에 반영)
 */
@Component
@RequiredArgsConstructor
public class StoryClusterSettings {

    private final SystemConfigService systemConfigService;

    public boolean isClusteringEnabled() {
        return systemConfigService.getBoolean(ConfigKey.STORY_CLUSTERING_ENABLED);
    }

    public StoryMatchThresholds loadThresholds() {
        return new StoryMatchThresholds(
                toDouble(ConfigKey.STORY_AUTO_SAME_SUBJECT_SIMILARITY),
                toDouble(ConfigKey.STORY_AUTO_SIMILARITY),
                toDouble(ConfigKey.STORY_CANDIDATE_SAME_SUBJECT_SIMILARITY),
                toDouble(ConfigKey.STORY_CANDIDATE_SIMILARITY),
                toDouble(ConfigKey.STORY_CANDIDATE_OTHER_PUBLISHER_SIMILARITY));
    }

    private double toDouble(ConfigKey key) {
        return systemConfigService.getDecimal(key).doubleValue();
    }
}
