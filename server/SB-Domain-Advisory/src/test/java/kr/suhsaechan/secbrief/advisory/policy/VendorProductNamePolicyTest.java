package kr.suhsaechan.secbrief.advisory.policy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class VendorProductNamePolicyTest {

    @Test
    void joinsVendorAndProductWhenProductDoesNotContainVendor() {
        assertThat(VendorProductNamePolicy.join("Cisco", "IOS XE")).isEqualTo("Cisco IOS XE");
    }

    @Test
    void skipsVendorWhenProductAlreadyStartsWithVendor() {
        assertThat(VendorProductNamePolicy.join("Acronis", "Acronis Backup")).isEqualTo("Acronis Backup");
        assertThat(VendorProductNamePolicy.join("Microsoft", "microsoft Exchange")).isEqualTo("microsoft Exchange");
        assertThat(VendorProductNamePolicy.join("nginx", "nginx")).isEqualTo("nginx");
    }

    @Test
    void keepsVendorWhenProductOnlyShareAPrefixOfAWord() {
        assertThat(VendorProductNamePolicy.join("Ivanti", "Ivantix")).isEqualTo("Ivanti Ivantix");
    }

    @Test
    void handlesMissingParts() {
        assertThat(VendorProductNamePolicy.join("", "Backup")).isEqualTo("Backup");
        assertThat(VendorProductNamePolicy.join("Acronis", "")).isEqualTo("Acronis");
        assertThat(VendorProductNamePolicy.join(null, null)).isEmpty();
    }
}
