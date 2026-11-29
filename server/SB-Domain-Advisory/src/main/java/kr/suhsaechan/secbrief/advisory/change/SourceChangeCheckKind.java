package kr.suhsaechan.secbrief.advisory.change;

/**
 * 변경 추적 실행 종류 3개 (source_change_check.check_kind)
 * NVD_BACKFILL 게시일 범위로 우리 NVD 기사 전체를 한 번 대조, NVD_MODIFIED 마지막 수정일 범위, EPSS FIRST 점수 받기
 */
public enum SourceChangeCheckKind {
    NVD_BACKFILL,
    NVD_MODIFIED,
    EPSS
}
