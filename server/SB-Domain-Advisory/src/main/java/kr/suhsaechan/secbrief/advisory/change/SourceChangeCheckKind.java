package kr.suhsaechan.secbrief.advisory.change;

/**
 * 변경 추적 실행 종류 4개 (source_change_check.check_kind)
 * NVD_BACKFILL 게시일 범위로 우리 NVD 기사 전체를 한 번 대조, NVD_MODIFIED 마지막 수정일 범위, EPSS FIRST 점수 받기,
 * NVD_VERSION_RANGE 영향 버전 범위 사실 값 1회 채우기 (#286)
 */
public enum SourceChangeCheckKind {
    NVD_BACKFILL,
    NVD_MODIFIED,
    EPSS,
    NVD_VERSION_RANGE
}
