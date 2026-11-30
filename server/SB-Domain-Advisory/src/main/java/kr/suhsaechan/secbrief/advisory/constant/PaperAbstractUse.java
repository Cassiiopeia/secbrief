package kr.suhsaechan.secbrief.advisory.constant;

import java.util.Locale;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 논문 출처의 초록 사용 범위 (source.paper_abstract_use, #193): 이용 조건이 확인된 만큼만 초록을 AI 요약 입력으로 씀
 * 값 3개: 초록 요약(CC0 메타데이터), 건별 CC 라이선스 초록만, 제목·링크만 (약관 확인 전 기본값)
 */
@Getter
@RequiredArgsConstructor
public enum PaperAbstractUse {

    SUMMARIZE("초록 요약"),
    CC_LICENSE_ONLY("CC BY·CC0 초록만 요약"),
    TITLE_LINK_ONLY("제목·링크만");

    // 초록을 써도 되는 라이선스 주소 앞부분 (CC BY 계열 전부, CC0)
    private static final String CREATIVE_COMMONS_BY_PREFIX = "creativecommons.org/licenses/by";
    private static final String CREATIVE_COMMONS_ZERO_PREFIX = "creativecommons.org/publicdomain/zero";

    private final String label;

    /** 출처 값 > 초록 사용 범위 (null 은 약관 미확인으로 보고 제목·링크만) */
    public static PaperAbstractUse orTitleLinkOnly(PaperAbstractUse paperAbstractUse) {
        return paperAbstractUse == null ? TITLE_LINK_ONLY : paperAbstractUse;
    }

    /** 이 출처 범위에서 논문 1건의 초록을 요약 입력으로 써도 되는지 (CC_LICENSE_ONLY 는 건별 라이선스 주소로 판정) */
    public boolean isAbstractUsable(String contentLicenseUrl) {
        return switch (this) {
            case SUMMARIZE -> true;
            case CC_LICENSE_ONLY -> isCreativeCommonsLicense(contentLicenseUrl);
            case TITLE_LINK_ONLY -> false;
        };
    }

    /** 출처 페이지를 따로 열어 초록을 받아 올 가치가 있는지 (제목·링크만이면 요청하지 않음) */
    public boolean canFetchAbstract() {
        return this != TITLE_LINK_ONLY;
    }

    // http·https, www 유무와 상관없이 CC BY 계열·CC0 주소인지
    private static boolean isCreativeCommonsLicense(String contentLicenseUrl) {
        if (contentLicenseUrl == null) {
            return false;
        }
        String lowerUrl = contentLicenseUrl.toLowerCase(Locale.ROOT);
        return lowerUrl.contains(CREATIVE_COMMONS_BY_PREFIX) || lowerUrl.contains(CREATIVE_COMMONS_ZERO_PREFIX);
    }
}
