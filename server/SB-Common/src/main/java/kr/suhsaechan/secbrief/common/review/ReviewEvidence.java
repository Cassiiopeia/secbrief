package kr.suhsaechan.secbrief.common.review;

/**
 * 근거 1건 (개인 식별 값 금지): 종류 안 근거 키 + 기사 id(기사 근거만) + 예시 글 + 횟수 + 같은 키가 또 오면 횟수를 더하는지
 * 기사 근거: 같은 기사는 한 번만 셈 / 횟수 근거: 같은 키(예: 날짜 칸)에 횟수를 더함
 */
public record ReviewEvidence(String evidenceKey, Long articleId, String sampleText, int hitCount, boolean isAccumulating) {

    // 근거 키·예시 최대 길이 (review_item_evidence 열)
    public static final int MAXIMUM_EVIDENCE_KEY_LENGTH = 64;
    public static final int MAXIMUM_SAMPLE_TEXT_LENGTH = 200;
    private static final String ARTICLE_KEY_PREFIX = "article:";

    public ReviewEvidence {
        if (evidenceKey == null || evidenceKey.isBlank() || evidenceKey.length() > MAXIMUM_EVIDENCE_KEY_LENGTH) {
            throw new IllegalArgumentException("evidence key must be 1.." + MAXIMUM_EVIDENCE_KEY_LENGTH + " characters");
        }
        if (hitCount < 1) {
            throw new IllegalArgumentException("hit count must be positive");
        }
    }

    /** 기사 1건 근거 (예시는 기사 제목을 조회 때 붙임) */
    public static ReviewEvidence ofArticle(long articleId) {
        return new ReviewEvidence(ARTICLE_KEY_PREFIX + articleId, articleId, null, 1, false);
    }

    /** 횟수 근거: 같은 키에 횟수를 더함 (예: day:2026-11-29, 그날 실패 3회) */
    public static ReviewEvidence ofCount(String evidenceKey, String sampleText, int hitCount) {
        return new ReviewEvidence(evidenceKey, null, sampleText, hitCount, true);
    }
}
