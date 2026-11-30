package kr.suhsaechan.secbrief.advisory.paper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 논문 제목 키: 대소문자·문장부호·공백 무시, SHA-256 64자, 한글 유지
 */
class PaperTitleKeyTest {

    @Test
    void ignoresCasePunctuationAndWhitespace() {
        assertThat(PaperTitleKey.of("Invented: A Toy-Scheme, Revisited!"))
                .isEqualTo(PaperTitleKey.of("  invented a toyscheme   REVISITED "));
    }

    @Test
    void returnsFullSha256Hex() {
        assertThat(PaperTitleKey.of("Invented Title")).hasSize(64).matches("[0-9a-f]{64}");
    }

    @Test
    void distinguishesDifferentWordsAndKeepsKoreanLetters() {
        assertThat(PaperTitleKey.of("가상 논문 하나")).isNotEqualTo(PaperTitleKey.of("가상 논문 둘"));
        assertThat(PaperTitleKey.of("Invented Title One")).isNotEqualTo(PaperTitleKey.of("Invented Title Two"));
    }
}
