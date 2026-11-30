package kr.suhsaechan.secbrief.application.review.alert;

import kr.suhsaechan.secbrief.member.constant.InterestKind;

/**
 * 알림 오탐 검토 대상 (review_kind ALERT_MISMATCH): 관심 기술 1개 <-> 기사 1건 연결
 * 대상 키 모양: {종류}:{code}:article:{기사 번호} (예: PRODUCT:apache-tomcat:article:42)
 */
public record AlertMismatchTarget(InterestKind kind, String code, long articleId) {

    private static final String KEY_DELIMITER = ":";
    private static final String ARTICLE_SEGMENT = "article";
    // 종류, code, article, 번호
    private static final int KEY_PART_COUNT = 4;

    public String toTargetKey() {
        return kind.name() + KEY_DELIMITER + code + KEY_DELIMITER + ARTICLE_SEGMENT + KEY_DELIMITER + articleId;
    }

    /** 대상 키 > 대상 (모양이 다르면 null) */
    public static AlertMismatchTarget fromTargetKey(String targetKey) {
        String[] parts = targetKey == null ? new String[0] : targetKey.split(KEY_DELIMITER);
        if (parts.length != KEY_PART_COUNT || !ARTICLE_SEGMENT.equals(parts[2])) {
            return null;
        }
        try {
            return new AlertMismatchTarget(InterestKind.valueOf(parts[0]), parts[1], Long.parseLong(parts[3]));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
