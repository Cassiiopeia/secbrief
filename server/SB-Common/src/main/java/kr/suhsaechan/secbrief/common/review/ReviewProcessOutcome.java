package kr.suhsaechan.secbrief.common.review;

/**
 * 처리 1건 결과: 대상 id·종류, 실행한 동작, 처리기 결과 (안내 문구·설명)
 */
public record ReviewProcessOutcome(long itemId, String kindCode, ReviewAction action, ReviewActionResult result) {
}
