package kr.suhsaechan.secbrief.common.review;

/**
 * 처리기 실행 결과: 결과 대상(처리한 표·기록에 보임), 관리자 안내 문구, 감사·처리 기록 설명
 */
public record ReviewActionResult(String resolvedTarget, String message, String detail) {
}
