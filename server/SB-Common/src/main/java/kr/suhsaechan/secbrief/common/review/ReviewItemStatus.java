package kr.suhsaechan.secbrief.common.review;

/**
 * 검토 대상 상태 3개 (모든 검토 큐 공통, review_item.status 값 = 이름): PENDING 대기, RESOLVED 처리, IGNORED 무시
 * 처리 결과(승인·합침·별칭 추가 등)는 상태가 아니라 review_item.resolution_action (종류별 동작 code)
 */
public enum ReviewItemStatus {
    PENDING,
    RESOLVED,
    IGNORED
}
