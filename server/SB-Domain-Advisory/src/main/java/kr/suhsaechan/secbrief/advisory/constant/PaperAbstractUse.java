package kr.suhsaechan.secbrief.advisory.constant;

import java.util.regex.Pattern;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 논문 출처의 초록 사용 범위 (source.paper_abstract_use, #193): 이용 조건이 확인된 만큼만 초록을 AI 요약 입력으로 씀
 * 값 3개: 초록 요약(CC0 메타데이터), 건별 CC0·CC BY·CC BY-SA 초록만(NC·ND 제외, #217), 제목·링크만 (약관 확인 전 기본값)
 */
@Getter
@RequiredArgsConstructor
public enum PaperAbstractUse {

    SUMMARIZE("초록 요약"),
    CC_LICENSE_ONLY("CC0·CC BY·CC BY-SA 초록만 요약"),
    TITLE_LINK_ONLY("제목·링크만");

    // 요약 허용 CC 주소 3종 (http·https, www 유무 무관, 뒤에 버전·국가·legalcode 허용)
    // NC: 상업 앱이라 제외, ND: AI 요약이 변경물(Adapted Material)이라 제외
    // 예: /licenses/by/4.0/, /licenses/by-sa/3.0/us/, /licenses/by/4.0/legalcode, /publicdomain/zero/1.0/
    private static final Pattern SUMMARIZABLE_CREATIVE_COMMONS_URL = Pattern.compile(
            "^(?:https?://)?(?:www\\.)?creativecommons\\.org/(?:licenses/(?:by|by-sa)|publicdomain/zero)(?:[/?#].*)?$",
            Pattern.CASE_INSENSITIVE);

    private final String label;

    /** 출처 값 > 초록 사용 범위 (null 은 약관 미확인으로 보고 제목·링크만) */
    public static PaperAbstractUse orTitleLinkOnly(PaperAbstractUse paperAbstractUse) {
        return paperAbstractUse == null ? TITLE_LINK_ONLY : paperAbstractUse;
    }

    /** 이 출처 범위에서 논문 1건의 초록을 요약 입력으로 써도 되는지 (CC_LICENSE_ONLY 는 건별 라이선스 주소로 판정) */
    public boolean isAbstractUsable(String contentLicenseUrl) {
        return switch (this) {
            case SUMMARIZE -> true;
            case CC_LICENSE_ONLY -> isSummarizableCreativeCommonsLicense(contentLicenseUrl);
            case TITLE_LINK_ONLY -> false;
        };
    }

    /** 출처 페이지를 따로 열어 초록을 받아 올 가치가 있는지 (제목·링크만이면 요청하지 않음) */
    public boolean canFetchAbstract() {
        return this != TITLE_LINK_ONLY;
    }

    /** 저장된 논문의 초록을 출처에서 다시 받아도 되는지 (출처 전체가 요약 허용일 때만, 건별 라이선스 출처는 수집 때 판정으로 끝, #221) */
    public boolean canRefetchAbstract() {
        return this == SUMMARIZE;
    }

    // 허용 목록에 든 CC 주소인지 (by-nc·by-nd·by-nc-sa·by-nc-nd 와 그 밖의 주소는 false)
    private static boolean isSummarizableCreativeCommonsLicense(String contentLicenseUrl) {
        return contentLicenseUrl != null
                && SUMMARIZABLE_CREATIVE_COMMONS_URL.matcher(contentLicenseUrl.strip()).matches();
    }
}
