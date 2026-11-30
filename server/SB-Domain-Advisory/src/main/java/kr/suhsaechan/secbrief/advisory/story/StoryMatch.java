package kr.suhsaechan.secbrief.advisory.story;

/**
 * 두 기사 비교 결과: 등급 + 이유 + 점수 (제목 임베딩 코사인, CVE 는 1.0)
 */
public record StoryMatch(StoryMatchLevel level, StoryMatchReason reason, double score) {

    public boolean isAuto() {
        return level == StoryMatchLevel.AUTO;
    }

    /** 더 강한 짝인지: AUTO > CANDIDATE, 같은 등급은 점수 높은 쪽 */
    public boolean isStrongerThan(StoryMatch other) {
        if (other == null) {
            return true;
        }
        if (isAuto() != other.isAuto()) {
            return isAuto();
        }
        return score > other.score;
    }
}
