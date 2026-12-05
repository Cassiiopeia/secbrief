package kr.suhsaechan.secbrief.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 로그용 접속 주소: IP 글자만 남김, 길이 제한
 */
class ClientAddressLogTextTest {

    @Test
    void keepsAddressCharactersAndLimitsLength() {
        assertThat(ClientAddressLogText.toLogText("203.0.113.7")).isEqualTo("203.0.113.7");
        assertThat(ClientAddressLogText.toLogText("2001:db8::1")).isEqualTo("2001:db8::1");
        assertThat(ClientAddressLogText.toLogText("1.2.3.4\nforged")).isEqualTo("1.2.3.4?f???ed");
        assertThat(ClientAddressLogText.toLogText("1".repeat(100))).hasSize(45);
    }
}
