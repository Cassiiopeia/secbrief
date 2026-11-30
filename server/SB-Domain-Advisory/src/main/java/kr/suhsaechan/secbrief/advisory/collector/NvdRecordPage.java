package kr.suhsaechan.secbrief.advisory.collector;

import java.util.List;

/**
 * NVD 응답 1페이지의 CVE 지금 값 전부 + 다음 페이지 판정용 위치 값 (변경 추적용, 수집은 NvdPage)
 */
public record NvdRecordPage(
        List<NvdCveRecord> records,
        int startIndex,
        int resultsPerPage,
        int totalResults
) {

    /**
     * 다음 페이지 여부: startIndex + resultsPerPage < totalResults
     */
    public boolean hasNextPage() {
        return resultsPerPage > 0 && startIndex + resultsPerPage < totalResults;
    }
}
