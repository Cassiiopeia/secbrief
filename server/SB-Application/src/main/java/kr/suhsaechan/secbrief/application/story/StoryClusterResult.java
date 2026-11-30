package kr.suhsaechan.secbrief.application.story;

/**
 * 묶기 틱 1회 결과: 판정한 기사, 바로 묶은 기사, 후보로 올린 기사, 꺼져 있어 쉬었는지
 */
public record StoryClusterResult(int checkedCount, int joinedCount, int proposedCount, boolean isDisabled) {

    public static StoryClusterResult disabled() {
        return new StoryClusterResult(0, 0, 0, true);
    }
}
