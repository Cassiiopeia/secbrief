package kr.suhsaechan.secbrief.advisory.constant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 논문 초록 사용 범위: 요약은 항상, CC 라이선스만은 건별 주소로, 제목·링크만은 항상 안 씀, 값 없음은 제목·링크만
 */
class PaperAbstractUseTest {

    @Test
    void summarizeAlwaysUsesAbstract() {
        assertThat(PaperAbstractUse.SUMMARIZE.isAbstractUsable(null)).isTrue();
        assertThat(PaperAbstractUse.SUMMARIZE.canFetchAbstract()).isTrue();
    }

    @Test
    void creativeCommonsOnlyChecksEachLicense() {
        assertThat(PaperAbstractUse.CC_LICENSE_ONLY.isAbstractUsable("http://creativecommons.org/licenses/by/4.0/")).isTrue();
        assertThat(PaperAbstractUse.CC_LICENSE_ONLY.isAbstractUsable("https://creativecommons.org/licenses/by-nc-nd/4.0/")).isTrue();
        assertThat(PaperAbstractUse.CC_LICENSE_ONLY.isAbstractUsable("https://creativecommons.org/publicdomain/zero/1.0/")).isTrue();
        assertThat(PaperAbstractUse.CC_LICENSE_ONLY.isAbstractUsable("https://www.elsevier.com/tdm/userlicense/1.0/")).isFalse();
        assertThat(PaperAbstractUse.CC_LICENSE_ONLY.isAbstractUsable(null)).isFalse();
    }

    @Test
    void titleLinkOnlyNeverUsesAbstract() {
        assertThat(PaperAbstractUse.TITLE_LINK_ONLY.isAbstractUsable("https://creativecommons.org/licenses/by/4.0/")).isFalse();
        assertThat(PaperAbstractUse.TITLE_LINK_ONLY.canFetchAbstract()).isFalse();
        assertThat(PaperAbstractUse.orTitleLinkOnly(null)).isEqualTo(PaperAbstractUse.TITLE_LINK_ONLY);
    }
}
