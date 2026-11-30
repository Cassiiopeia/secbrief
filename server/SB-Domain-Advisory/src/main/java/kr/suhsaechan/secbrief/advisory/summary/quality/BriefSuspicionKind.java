package kr.suhsaechan.secbrief.advisory.summary.quality;

/**
 * 브리핑 의심 사유 8개 (관리자 화면 이름 + 원문 글이 있어야 보는지)
 * 원문 글 없이도 보는 것 3개: 사실 값과 다른 CVSS 점수, 너무 짧음, 일반 문구
 */
public enum BriefSuspicionKind {

    // 원문·사실 값에 없는 버전 (점이 있는 숫자 묶음, 예: 2.4.9)
    VERSION_NOT_IN_SOURCE("버전", true),
    // 원문·사실 값에 없는 숫자 (건수·날짜 등, 버전 밖)
    NUMBER_NOT_IN_SOURCE("숫자", true),
    // 원문·사실 값에 없는 CVE 번호
    CVE_NOT_IN_SOURCE("CVE 번호", true),
    // 사실 값 CVSS 점수와 다른 점수 (원문 글에도 없음)
    CVSS_MISMATCH("CVSS 점수", false),
    // 원문에 그 글자대로 없는 영향 대상 이름
    PRODUCT_NOT_IN_SOURCE("제품", true),
    // 원문에 없는 한자·가나 (번역 이상)
    FOREIGN_SCRIPT("번역 이상", true),
    // 무슨 일이 너무 짧음
    TOO_SHORT("너무 짧음", false),
    // 제품·숫자·제목 낱말 없는 일반 문구
    GENERIC("일반 문구", false);

    private final String label;
    private final boolean isSourceTextRequired;

    BriefSuspicionKind(String label, boolean isSourceTextRequired) {
        this.label = label;
        this.isSourceTextRequired = isSourceTextRequired;
    }

    public String getLabel() {
        return label;
    }

    public boolean isSourceTextRequired() {
        return isSourceTextRequired;
    }
}
