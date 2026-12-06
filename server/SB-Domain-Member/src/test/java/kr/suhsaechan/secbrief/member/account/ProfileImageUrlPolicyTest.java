package kr.suhsaechan.secbrief.member.account;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 프로필 사진 주소 (#309): https 유지, http > https, 그 밖의 값은 없음
 */
class ProfileImageUrlPolicyTest {

    @Test
    void keepsHttpsAndUpgradesHttp() {
        assertThat(ProfileImageUrlPolicy.toAcceptedUrl("https://example.com/a.jpg?s=96")).isEqualTo("https://example.com/a.jpg?s=96");
        assertThat(ProfileImageUrlPolicy.toAcceptedUrl(" http://example.com/a.jpg ")).isEqualTo("https://example.com/a.jpg");
    }

    @Test
    void dropsValuesThatAreNotShortWebAddresses() {
        assertThat(ProfileImageUrlPolicy.toAcceptedUrl(null)).isNull();
        assertThat(ProfileImageUrlPolicy.toAcceptedUrl(12)).isNull();
        assertThat(ProfileImageUrlPolicy.toAcceptedUrl("")).isNull();
        assertThat(ProfileImageUrlPolicy.toAcceptedUrl("file:///etc/passwd")).isNull();
        assertThat(ProfileImageUrlPolicy.toAcceptedUrl("javascript:alert(1)")).isNull();
        assertThat(ProfileImageUrlPolicy.toAcceptedUrl("https:///no-host")).isNull();
        assertThat(ProfileImageUrlPolicy.toAcceptedUrl("https://exa mple.com")).isNull();
        assertThat(ProfileImageUrlPolicy.toAcceptedUrl("https://example.com/" + "a".repeat(ProfileImageUrlPolicy.MAXIMUM_LENGTH))).isNull();
    }
}
