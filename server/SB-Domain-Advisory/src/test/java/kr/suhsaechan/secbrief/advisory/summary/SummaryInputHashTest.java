package kr.suhsaechan.secbrief.advisory.summary;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 요약 입력 해시: 공백·줄바꿈만 다르면 같음 (NVD 표본 실측), 글자가 바뀌면 다름, 빈 입력은 null
 */
class SummaryInputHashTest {

    @Test
    void ignoresWhitespaceOnlyChanges() {
        String before = "In JetBrains TeamCity before 2026.1.3, \n2025.11.7 remote code execution was possible";
        String after = "In JetBrains TeamCity before 2026.1.3, 2025.11.7 remote code execution was possible";

        assertThat(SummaryInputHash.of(before)).isEqualTo(SummaryInputHash.of(after)).hasSize(64);
    }

    @Test
    void differsWhenVersionChanges() {
        assertThat(SummaryInputHash.of("fixed in Firefox 161"))
                .isNotEqualTo(SummaryInputHash.of("fixed in Firefox 161 and Thunderbird 161"));
    }

    @Test
    void returnsNullForEmptyInput() {
        assertThat(SummaryInputHash.of(null)).isNull();
        assertThat(SummaryInputHash.of(" \n ")).isNull();
    }
}
