package kr.suhsaechan.secbrief.advisory.paper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * LaTeX 악센트 > 유니코드: 이슈 #200 저자 예시, 악센트 16종 중 주요 형태, 특수 글자, 수식 명령은 그대로
 */
class LatexAccentDecoderTest {

    @Test
    void decodesAuthorNamesFromIssueExamples() {
        assertThat(LatexAccentDecoder.toUnicodeText("Felix D\\\"orre")).isEqualTo("Felix Dörre");
        assertThat(LatexAccentDecoder.toUnicodeText("Ivan Saboli\\'c")).isEqualTo("Ivan Sabolić");
        assertThat(LatexAccentDecoder.toUnicodeText("Jo\\~ao R. Campos")).isEqualTo("João R. Campos");
        assertThat(LatexAccentDecoder.toUnicodeText("Nicol\\'as E. D\\'iaz Ferreyra")).isEqualTo("Nicolás E. Díaz Ferreyra");
        assertThat(LatexAccentDecoder.toUnicodeText("Milan \\v{S}alko")).isEqualTo("Milan Šalko");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "\\`a|à",
            "\\^o|ô",
            "\\\"{o}|ö",
            "{\\\"o}|ö",
            "{\\\"{o}}|ö",
            "\\c{c}|ç",
            "\\c c|ç",
            "\\H{o}|ő",
            "\\k{a}|ą",
            "\\.z|ż",
            "\\'\\i|í",
            "\\'{\\i}|í",
            "Gau\\ss|Gauß",
            "Gau{\\ss}|Gauß",
            "Bj\\o rn|Bjørn",
            "{\\O}stergaard|Østergaard",
            "\\AA{}berg|Åberg",
            "{\\aa}ke|åke",
            "\\L{}ukasz|Łukasz",
    })
    void decodesAccentAndSpecialLetterForms(String latexText, String expectedText) {
        assertThat(LatexAccentDecoder.toUnicodeText(latexText)).isEqualTo(expectedText);
    }

    @Test
    void keepsMathCommandsAndPlainTextAsIs() {
        assertThat(LatexAccentDecoder.toUnicodeText("$\\alpha$-Privacy with \\vec{x} and \\lambda, \\beta, \\omega"))
                .isEqualTo("$\\alpha$-Privacy with \\vec{x} and \\lambda, \\beta, \\omega");
        assertThat(LatexAccentDecoder.toUnicodeText("Plain {Title}")).isEqualTo("Plain {Title}");
        assertThat(LatexAccentDecoder.toUnicodeText(null)).isNull();
    }
}
