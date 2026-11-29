package kr.suhsaechan.secbrief.advisory.collector;

/**
 * NVD 날짜 범위 질의 종류 2개: 게시일(pubStartDate·pubEndDate), 마지막 수정일(lastModStartDate·lastModEndDate)
 */
public enum NvdDateWindowKind {
    PUBLISHED("pubStartDate", "pubEndDate"),
    LAST_MODIFIED("lastModStartDate", "lastModEndDate");

    private final String startParameterName;
    private final String endParameterName;

    NvdDateWindowKind(String startParameterName, String endParameterName) {
        this.startParameterName = startParameterName;
        this.endParameterName = endParameterName;
    }

    public String startParameterName() {
        return startParameterName;
    }

    public String endParameterName() {
        return endParameterName;
    }
}
