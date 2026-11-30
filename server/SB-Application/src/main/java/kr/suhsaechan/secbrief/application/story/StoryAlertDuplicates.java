package kr.suhsaechan.secbrief.application.story;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * 알림 틱 1회의 묶음 중복 판정 값: 후보 기사 > 묶음, 이미 알린 묶음(공통 기록·기기별 기록)
 * 판정: 같은 묶음의 다른 기사를 이미 받았거나(7일 안) 이번 틱에 먼저 받을 기사면 중복
 */
public final class StoryAlertDuplicates {

    private static final StoryAlertDuplicates NONE = new StoryAlertDuplicates(Map.of(), Set.of(), Map.of());

    private final Map<Long, Long> storyIdByArticleId;
    // 공통 기록(알림함 목록)에 이미 실린 묶음: 모든 기기가 받은 것으로 봄
    private final Set<Long> sharedNotifiedStoryIds;
    // 기기 전용 기록에 실린 묶음
    private final Map<Long, Set<Long>> notifiedStoryIdsByDeviceId;

    StoryAlertDuplicates(Map<Long, Long> storyIdByArticleId, Set<Long> sharedNotifiedStoryIds,
                         Map<Long, Set<Long>> notifiedStoryIdsByDeviceId) {
        this.storyIdByArticleId = storyIdByArticleId;
        this.sharedNotifiedStoryIds = sharedNotifiedStoryIds;
        this.notifiedStoryIdsByDeviceId = notifiedStoryIdsByDeviceId;
    }

    /** 묶음 정보 없음 (조회 실패·묶인 기사 없음): 아무것도 빼지 않음 */
    public static StoryAlertDuplicates none() {
        return NONE;
    }

    /** 공통 기록 후보 거르기: 이미 공통 기록에 실린 묶음 + 이번 목록에서 같은 묶음 두 번째부터 뺌 (순서 유지) */
    public <T> List<T> filterShared(List<T> candidates, Function<T, Long> toArticleId) {
        Set<Long> includedStoryIds = new HashSet<>(sharedNotifiedStoryIds);
        return candidates.stream()
                .filter(candidate -> {
                    Long storyId = storyIdByArticleId.get(toArticleId.apply(candidate));
                    return storyId == null || includedStoryIds.add(storyId);
                })
                .toList();
    }

    /**
     * 기기 1대 판정 중복인지: 이 기기가 받은 묶음(공통 + 기기 기록 + 이번 틱에 고른 것)에 같은 묶음이 있음
     * 중복이 아니면 이번 틱에 고른 묶음에 넣음 (deviceSelectedStoryIds 는 기기마다 새로)
     */
    public boolean isDuplicateForDevice(long articleId, long deviceId, Set<Long> deviceSelectedStoryIds) {
        Long storyId = storyIdByArticleId.get(articleId);
        if (storyId == null) {
            return false;
        }
        boolean isAlreadyNotified = sharedNotifiedStoryIds.contains(storyId)
                || notifiedStoryIdsByDeviceId.getOrDefault(deviceId, Set.of()).contains(storyId);
        return isAlreadyNotified || !deviceSelectedStoryIds.add(storyId);
    }
}
