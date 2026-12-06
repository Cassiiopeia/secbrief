package kr.suhsaechan.secbrief.member.account;

/**
 * 계정의 대응 기록 상태별 건수
 */
public record CveResponseCounts(long checkedCount, long actionedCount, long notApplicableCount) {

    public long totalCount() {
        return checkedCount + actionedCount + notApplicableCount;
    }
}
