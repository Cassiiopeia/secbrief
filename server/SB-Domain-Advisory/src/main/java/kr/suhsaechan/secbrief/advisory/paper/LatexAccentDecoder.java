package kr.suhsaechan.secbrief.advisory.paper;

import java.text.Normalizer;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * LaTeX 악센트·특수 글자 > 유니코드 (D\"orre > Dörre, Jo\~ao > João, \v{S}alko > Šalko, \ss > ß, #200)
 * 악센트 명령·특수 글자 명령만 바꿈, 수식 명령(\alpha, \vec{x})·그 밖의 백슬래시는 그대로
 */
public final class LatexAccentDecoder {

    private static final char LATEX_COMMAND_START = '\\';

    // 악센트 명령 > 결합 부호 (부호 7개 + 글자 9개)
    private static final Map<String, String> COMBINING_MARK_BY_ACCENT = Map.ofEntries(
            Map.entry("\"", "̈"), // 분음 ö
            Map.entry("'", "́"),  // 양음 é
            Map.entry("`", "̀"),  // 억음 à
            Map.entry("^", "̂"),  // 곡절 ô
            Map.entry("~", "̃"),  // 물결 ã
            Map.entry("=", "̄"),  // 장음 ā
            Map.entry(".", "̇"),  // 윗점 ż
            Map.entry("u", "̆"),  // 단음 ă
            Map.entry("v", "̌"),  // 역곡절 š
            Map.entry("H", "̋"),  // 겹양음 ő
            Map.entry("c", "̧"),  // 세디유 ç
            Map.entry("k", "̨"),  // 오고넥 ą
            Map.entry("r", "̊"),  // 윗고리 å
            Map.entry("b", "̱"),  // 아래 장음
            Map.entry("d", "̣"),  // 아랫점 ạ
            Map.entry("t", "͡")); // 이음 부호

    // 특수 글자 명령 > 글자 (\i \j 는 점 없는 i j, 악센트 밑글자로 오면 i j 로 다룸)
    private static final Map<String, String> LETTER_BY_SPECIAL_COMMAND = Map.ofEntries(
            Map.entry("ss", "ß"), Map.entry("aa", "å"), Map.entry("AA", "Å"),
            Map.entry("ae", "æ"), Map.entry("AE", "Æ"), Map.entry("oe", "œ"), Map.entry("OE", "Œ"),
            Map.entry("o", "ø"), Map.entry("O", "Ø"), Map.entry("l", "ł"), Map.entry("L", "Ł"),
            Map.entry("i", "ı"), Map.entry("j", "ȷ"));

    // 악센트 밑글자: 영문 1자 또는 \i \j
    private static final String ACCENT_BASE = "(\\\\[ij](?![A-Za-z])|[A-Za-z])";
    // 악센트 명령 2종
    // 부호 악센트: \"o, \" o, \"{o} (글자 바로 뒤 가능)
    // 글자 악센트: \v{S}, \c c (공백·중괄호 필수, \vec \beta 같은 명령과 구분)
    private static final Pattern ACCENT_COMMAND = Pattern.compile(
            "\\\\(?:([\"'`^~=.])\\s*(?:\\{\\s*" + ACCENT_BASE + "\\s*\\}|" + ACCENT_BASE + ")"
                    + "|([uvHckrbdt])(?:\\s*\\{\\s*" + ACCENT_BASE + "\\s*\\}|\\s+" + ACCENT_BASE + "))");
    // 특수 글자 명령: 뒤가 영문이 아니어야 함 (\omega \lambda 제외), 뒤따르는 {} 나 공백 1칸은 명령 끝 표시라 지움
    private static final Pattern SPECIAL_LETTER_COMMAND = Pattern.compile(
            "\\\\(ss|aa|AA|ae|AE|oe|OE|o|O|l|L|i|j)(?![A-Za-z])(?:\\{\\}|\\s)?");
    // 바꾼 글자 1개만 감싼 중괄호: {ö} > ö (영문+결합 부호 또는 비ASCII 글자 1개, 수식 {x} 는 그대로)
    private static final Pattern BRACED_DECODED_LETTER = Pattern.compile("\\{([A-Za-z]\\p{M}+|[^\\x00-\\x7F{}])\\}");

    private LatexAccentDecoder() {
    }

    /** LaTeX 악센트 > 유니코드 글자 (백슬래시가 없으면 그대로, null 은 null) */
    public static String toUnicodeText(String text) {
        if (text == null || text.indexOf(LATEX_COMMAND_START) < 0) {
            return text;
        }
        String accentDecodedText = ACCENT_COMMAND.matcher(text).replaceAll(LatexAccentDecoder::toAccentedLetter);
        String letterDecodedText = SPECIAL_LETTER_COMMAND.matcher(accentDecodedText)
                .replaceAll(match -> Matcher.quoteReplacement(LETTER_BY_SPECIAL_COMMAND.get(match.group(1))));
        String braceRemovedText = BRACED_DECODED_LETTER.matcher(letterDecodedText).replaceAll("$1");
        return Normalizer.normalize(braceRemovedText, Normalizer.Form.NFC);
    }

    // 그룹: 1 부호 악센트, 2·3 그 밑글자 / 4 글자 악센트, 5·6 그 밑글자
    private static String toAccentedLetter(MatchResult match) {
        boolean isSymbolAccent = match.group(1) != null;
        String accent = isSymbolAccent ? match.group(1) : match.group(4);
        String baseLetter = isSymbolAccent ? firstNonNull(match.group(2), match.group(3)) : firstNonNull(match.group(5), match.group(6));
        // \i \j 밑글자 > i j (점 위에 악센트가 겹치지 않게 점 없는 글자를 쓰는 LaTeX 관례)
        String plainBaseLetter = baseLetter.startsWith("\\") ? baseLetter.substring(1) : baseLetter;
        return Matcher.quoteReplacement(plainBaseLetter + COMBINING_MARK_BY_ACCENT.get(accent));
    }

    private static String firstNonNull(String first, String second) {
        return first != null ? first : second;
    }
}
