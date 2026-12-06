package kr.suhsaechan.secbrief.advisory.story;

/**
 * 제목 임베딩 코사인 기준 값 5개 (ConfigKey STORY_* 가 원본, 관리자 설정 화면에서 바꿈)
 * 기본값 근거: 운영 사본 실측 (docs/superpowers/specs/2026-11-29-story-clustering-design.md 2장), 하향은 판정한 후보 164쌍 결과 (docs/superpowers/specs/2026-12-06-story-threshold-lowering-design.md)
 */
public record StoryMatchThresholds(
        // 같은 이름 + 이 값 이상 > 바로 묶음
        double autoSameSubjectSimilarity,
        // 이름 없이 이 값 이상 > 바로 묶음 (안전망)
        double autoSimilarity,
        // 같은 이름 + 이 값 이상 > 후보
        double candidateSameSubjectSimilarity,
        // 같은 매체 이 값 이상 > 후보
        double candidateSimilarity,
        // 다른 매체 이 값 이상 > 후보 (영어·한글 이름 차이로 이름이 안 맞는 같은 사건)
        double candidateOtherPublisherSimilarity
) {

    public static StoryMatchThresholds defaults() {
        return new StoryMatchThresholds(0.70, 0.85, 0.65, 0.80, 0.75);
    }
}
