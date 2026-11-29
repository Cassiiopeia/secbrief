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
    void masksExpoPushToken() {
        assertThat(SensitiveLogMasker.mask("token ExponentPushToken[xYz123AbC] registered"))
                .isEqualTo("token ExponentPushToken[***] registered");
    }

    @Test
    void masksAiApiKeys() {
        assertThat(SensitiveLogMasker.mask("key sk-ant-api03-abcdefghijklmnopqrstuv end")).isEqualTo("key *** end");
        assertThat(SensitiveLogMasker.mask("google AIzaSyA1234567890abcdefghijklmn")).isEqualTo("google ***");
    }

    @Test
    void masksNamedSecretsInTextAndJson() {
        assertThat(SensitiveLogMasker.mask("login password=hunter22, user=admin")).isEqualTo("login password=***, user=admin");
        assertThat(SensitiveLogMasker.mask("{\"apiKey\":\"abc123def\",\"model\":\"m\"}"))
                .isEqualTo("{\"apiKey\":\"***\",\"model\":\"m\"}");
        assertThat(SensitiveLogMasker.mask("x-api-key: secretvalue1")).isEqualTo("x-api-key: ***");
    }

    @Test
    void masksJdbcPasswordParameter() {
        assertThat(SensitiveLogMasker.mask("jdbc:postgresql://db:5432/app?user=a&password=pw123"))
                .isEqualTo("jdbc:postgresql://db:5432/app?user=a&password=***");
    }

    @Test
    void masksEmailKeepingFirstLetterAndDomain() {
        assertThat(SensitiveLogMasker.mask("sent to alice.kim@example.com ok")).isEqualTo("sent to a***@example.com ok");
    }

    @Test
    void keepsOrdinaryLogText() {
        String ordinaryText = "[article collect] collected NVD : new=3, merged=0, path=/api/v1/articles/12";
        assertThat(SensitiveLogMasker.mask(ordinaryText)).isEqualTo(ordinaryText);
        assertThat(SensitiveLogMasker.mask(null)).isNull();
    }
}
