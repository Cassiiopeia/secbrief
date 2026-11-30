package kr.suhsaechan.secbrief.advisory.constant;

/**
 * 출처 코드 상수: source.code 시드값과 같아야 함 (V0.3.0, V0.5.0, V0.18.4 마이그레이션)
 */
public final class SourceCode {

    // KISA 보호나라 4곳: 보안공지, 취약점 정보, 보고서·가이드, 경보단계 (코드가 모두 KISA 로 시작)
    public static final String KISA = "KISA";
    public static final String KISA_VULNERABILITY = "KISA_VULNERABILITY";
    public static final String KISA_REPORT = "KISA_REPORT";
    public static final String KISA_ALERT_LEVEL = "KISA_ALERT_LEVEL";
    public static final String CISA_KEV = "CISA_KEV";
    public static final String NVD = "NVD";
    public static final String DAILYSECU = "DAILYSECU";
    public static final String THE_HACKER_NEWS = "THE_HACKER_NEWS";
    public static final String BLEEPING_COMPUTER = "BLEEPING_COMPUTER";
    // 보안 전문 매체 뉴스 14곳 (#192): 국내 1곳 + 해외 13곳 (일반 매체는 보안 섹션 피드)
    public static final String BOANNEWS = "BOANNEWS";
    public static final String SECURITY_WEEK = "SECURITY_WEEK";
    public static final String DARK_READING = "DARK_READING";
    public static final String THE_RECORD = "THE_RECORD";
    public static final String HELP_NET_SECURITY = "HELP_NET_SECURITY";
    public static final String KREBS_ON_SECURITY = "KREBS_ON_SECURITY";
    public static final String CYBERSCOOP = "CYBERSCOOP";
    public static final String SANS_ISC = "SANS_ISC";
    public static final String THE_REGISTER_SECURITY = "THE_REGISTER_SECURITY";
    public static final String ARS_TECHNICA_SECURITY = "ARS_TECHNICA_SECURITY";
    public static final String WIRED_SECURITY = "WIRED_SECURITY";
    public static final String CSO_ONLINE = "CSO_ONLINE";
    public static final String INFOSECURITY_MAGAZINE = "INFOSECURITY_MAGAZINE";
    public static final String SCHNEIER_ON_SECURITY = "SCHNEIER_ON_SECURITY";
    // GitHub 보안 권고 2곳: critical 등급, high 등급 (긴급 여부는 등급이 아니라 점수·KEV 규칙으로 판정)
    public static final String GHSA = "GHSA";
    public static final String GHSA_HIGH = "GHSA_HIGH";
    // 운영체제·런타임 공식 보안 권고 4곳 (해외 공지: kind ADVISORY, region OVERSEAS)
    public static final String UBUNTU_USN = "UBUNTU_USN";
    public static final String DEBIAN_DSA = "DEBIAN_DSA";
    public static final String REDHAT_RHSA = "REDHAT_RHSA";
    public static final String NODEJS_SECURITY = "NODEJS_SECURITY";
    // 보안 논문 출처 8곳 (kind PAPER, #193): 프리프린트 2곳, Crossref 2곳(학술지·ACM CCS), 학회 페이지 3곳, 국내 KCI
    public static final String ARXIV_CS_CR = "ARXIV_CS_CR";
    public static final String IACR_EPRINT = "IACR_EPRINT";
    public static final String CROSSREF_SECURITY_JOURNALS = "CROSSREF_SECURITY_JOURNALS";
    public static final String ACM_CCS = "ACM_CCS";
    public static final String USENIX_SECURITY = "USENIX_SECURITY";
    public static final String IEEE_SP = "IEEE_SP";
    public static final String NDSS = "NDSS";
    public static final String KCI_PAPERS = "KCI_PAPERS";

    private SourceCode() {
    }

    /** KISA 보호나라 출처인지 (4곳 공통) */
    public static boolean isKisa(String sourceCode) {
        return sourceCode != null && sourceCode.startsWith(KISA);
    }
}
