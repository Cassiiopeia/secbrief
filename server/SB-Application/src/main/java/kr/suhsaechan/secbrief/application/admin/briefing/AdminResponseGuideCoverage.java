package kr.suhsaechan.secbrief.application.admin.briefing;

/**
 * 대응 모아보기 연결률 (최근 30일 수집한 CVE 취약점 기사): 전체 수, 같은 CVE 의 공식 대응(공지 출처)이 있는 수
 * 제품 이름·제조사로 묶는 규칙은 세지 않음 (실제 화면보다 조금 낮게 나옴)
 */
public record AdminResponseGuideCoverage(long cveArticleCount, long linkedArticleCount) {

    public long linkRatePercent() {
        return cveArticleCount == 0 ? 0 : Math.round(linkedArticleCount * 100.0 / cveArticleCount);
    }
}
