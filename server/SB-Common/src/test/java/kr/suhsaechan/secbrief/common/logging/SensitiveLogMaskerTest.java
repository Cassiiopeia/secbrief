package kr.suhsaechan.secbrief.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 민감값 가리기 6종: Bearer, Expo 푸시 토큰, AI 키, 이름=값 비밀, JDBC 비밀번호, 이메일 (가리지 않을 글은 그대로)
 */
class SensitiveLogMaskerTest {

    @Test
    void masksBearerToken() {
        assertThat(SensitiveLogMasker.mask("header Bearer abcdefghijklmnop.qrs"))
                .isEqualTo("header Bearer ***").doesNotContain("abcdefghijklmnop");
    }

    @Test
    void masksNamedSecretsInTextAndJson() {
        assertThat(SensitiveLogMasker.mask("login password=hunter22, user=admin")).isEqualTo("login password=***, user=admin");
        assertThat(SensitiveLogMasker.mask("{\"apiKey\":\"abc123def\",\"model\":\"m\"}"))
                .isEqualTo("{\"apiKey\":\"***\",\"model\":\"m\"}");
        assertThat(SensitiveLogMasker.mask("x-api-key: secretvalue1")).isEqualTo("x-api-key: ***");
    }
}
