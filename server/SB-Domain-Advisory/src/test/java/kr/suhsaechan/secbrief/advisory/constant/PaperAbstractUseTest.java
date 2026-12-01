package kr.suhsaechan.secbrief.advisory.constant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 논문 초록 사용 범위: 요약은 항상, CC 라이선스만은 건별 주소로, 제목·링크만은 항상 안 씀, 값 없음은 제목·링크만
 * CC 라이선스만: CC0·CC BY·CC BY-SA 허용, NC·ND·비CC 거부 (#217)
 */
class PaperAbstractUseTest {

    @Test
    void summarizeAlwaysUsesAbstract() {
        assertThat(PaperAbstractUse.SUMMARIZE.isAbstractUsable(null)).isTrue();
        assertThat(PaperAbstractUse.SUMMARIZE.canFetchAbstract()).isTrue();
        // 저장된 논문 초록 다시 받기는 출처 전체 요약 허용만 (#221)
        assertThat(PaperAbstractUse.SUMMARIZE.canRefetchAbstract()).isTrue();
        assertThat(PaperAbstractUse.CC_LICENSE_ONLY.canRefetchAbstract()).isFalse();
        assertThat(PaperAbstractUse.TITLE_LINK_ONLY.canRefetchAbstract()).isFalse();
    }

    // 운영 Crossref 실제 값(/legalcode, http) 포함
    @ParameterizedTest
    @ValueSource(strings = {
            "http://creativecommons.org/licenses/by/4.0/",
            "https://creativecommons.org/licenses/by/4.0/legalcode",
            "https://creativecommons.org/licenses/by/3.0/us/",
            "https://www.creativecommons.org/licenses/by",
            "HTTPS://CreativeCommons.org/licenses/BY-SA/4.0/",
            "https://creativecommons.org/licenses/by-sa/2.0/kr/",
            "https://creativecommons.org/publicdomain/zero/1.0/",
            "creativecommons.org/licenses/by/4.0/"
    })
    void creativeCommonsOnlyAllowsSummarizableLicenses(String contentLicenseUrl) {
        assertThat(PaperAbstractUse.CC_LICENSE_ONLY.isAbstractUsable(contentLicenseUrl)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://creativecommons.org/licenses/by-nc/4.0/",
            "https://creativecommons.org/licenses/by-nc-sa/4.0/",
            "http://creativecommons.org/licenses/by-nc-nd/4.0/",
            "https://creativecommons.org/licenses/by-nd/4.0/",
            "https://creativecommons.org/licenses/by-nd/3.0/us/",
            "https://creativecommons.org/licenses/byx/4.0/",
            "https://creativecommons.org/publicdomain/mark/1.0/",
            "https://example.org/creativecommons.org/licenses/by/4.0/",
            "https://www.elsevier.com/tdm/userlicense/1.0/",
            ""
    })
    void creativeCommonsOnlyRejectsOtherLicenses(String contentLicenseUrl) {
        assertThat(PaperAbstractUse.CC_LICENSE_ONLY.isAbstractUsable(contentLicenseUrl)).isFalse();
    }

    @Test
    void creativeCommonsOnlyRejectsMissingLicense() {
        assertThat(PaperAbstractUse.CC_LICENSE_ONLY.isAbstractUsable(null)).isFalse();
    }

    @Test
    void titleLinkOnlyNeverUsesAbstract() {
        assertThat(PaperAbstractUse.TITLE_LINK_ONLY.isAbstractUsable("https://creativecommons.org/licenses/by/4.0/")).isFalse();
        assertThat(PaperAbstractUse.TITLE_LINK_ONLY.canFetchAbstract()).isFalse();
        assertThat(PaperAbstractUse.orTitleLinkOnly(null)).isEqualTo(PaperAbstractUse.TITLE_LINK_ONLY);
    }
}
