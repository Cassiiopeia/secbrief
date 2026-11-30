package kr.suhsaechan.secbrief.advisory.story;

/**
 * 묶인 이유 5개: SAME_CVE 같은 CVE, SAME_SUBJECT 같은 이름 + 제목 비슷, SIMILAR_TITLE 제목 비슷, ADMIN 관리자, FIRST 묶음의 첫 기사
 * article_story_member.match_reason 값 (16자 이내), 같은 사건 후보의 review_item.origin 앞부분
 */
public enum StoryMatchReason {
    SAME_CVE,
    SAME_SUBJECT,
    SIMILAR_TITLE,
    ADMIN,
    FIRST
}
