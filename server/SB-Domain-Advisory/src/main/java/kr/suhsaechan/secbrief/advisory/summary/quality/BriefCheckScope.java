package kr.suhsaechan.secbrief.advisory.summary.quality;

/**
 * 점검 범위 2개 (brief_quality_check.check_scope)
 */
public enum BriefCheckScope {
    // 원문 글 + 사실 값과 대조 (의심 사유 8개 전부)
    FULL,
    // 원문 글을 받지 못해 제목·사실 값만 (원문 글이 필요 없는 사유만)
    FACTS_ONLY
}
