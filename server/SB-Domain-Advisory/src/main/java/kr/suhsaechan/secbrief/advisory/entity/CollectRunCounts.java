package kr.suhsaechan.secbrief.advisory.entity;

/**
 * 수집 1회 항목 수 5개 + 응답 코드: 받은 항목, 정규화 실패, 이미 있는 링크, 새 기사, 기존 기사에 합침 (#167)
 * httpStatus: 성공 200, 변경 없음 304 (출처가 응답 코드를 주지 않는 수집은 null)
 */
public record CollectRunCounts(int fetchedCount, int rejectedCount, int duplicateCount, int createdCount, int mergedCount,
                               Integer httpStatus) {

    // 응답 코드: 본문 받음, 변경 없음
    public static final int HTTP_STATUS_OK = 200;
    public static final int HTTP_STATUS_NOT_MODIFIED = 304;

    /** 변경 없음 (304: 받은 항목 없음) */
    public static CollectRunCounts notModified() {
        return new CollectRunCounts(0, 0, 0, 0, 0, HTTP_STATUS_NOT_MODIFIED);
    }
}
