package kr.suhsaechan.secbrief.advisory.policy;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 단위 환산 숫자 근거 확인 (순수 함수): 원문 "700 Million" > 쓴 글 "7억" 처럼 값이 같으면 근거 있음
 * 원문 값 3종: 숫자 그대로, 영어 단위(thousand·million·billion·trillion, K·M·B), 한국어 단위(천·백만·천만·만·억·조)
 */
final class ScaledNumberGrounding {

    private static final String NUMBER = "\\d{1,3}(?:,\\d{3})+(?:\\.\\d+)?|\\d+(?:\\.\\d+)?";
    // 숫자 바로 뒤의 한국어 단위 (긴 단위 먼저: 천만 > 천), 단위 앞은 공백 없이 붙여 씀 ("5만큼" 같은 말은 드묾)
    private static final String KOREAN_UNIT = "천만|백만|조|억|만|천";
    private static final String KOREAN_PART = "(?:" + NUMBER + ")(?:" + KOREAN_UNIT + ")";
    // 한국어 단위 숫자 묶음: "1억 4천만", "1,400만", "7억"
    private static final Pattern KOREAN_SCALED_CHAIN = Pattern.compile(
            "(?<![\\d.,])" + KOREAN_PART + "(?:\\s?" + KOREAN_PART + ")*");
    private static final Pattern KOREAN_SCALED_PART = Pattern.compile("(" + NUMBER + ")(" + KOREAN_UNIT + ")");
    // 영어 단위 숫자: "700 Million", "$1.4M", "3bn"
    private static final Pattern ENGLISH_SCALED_NUMBER = Pattern.compile(
            "(?<![\\d.,])(" + NUMBER + ")(?:\\s(thousand|million|billion|trillion)\\b|(bn|[kKmMbB])(?![A-Za-z]))",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern PLAIN_NUMBER = Pattern.compile("(?<![\\d.,])(?:" + NUMBER + ")(?![\\d]|\\.\\d)");
    private static final Pattern PLAIN_NUMBER_TOKEN = Pattern.compile(NUMBER);

    private static final Map<String, BigDecimal> KOREAN_UNIT_MULTIPLIER = Map.of(
            "천", BigDecimal.valueOf(1_000L), "만", BigDecimal.valueOf(10_000L), "백만", BigDecimal.valueOf(1_000_000L),
            "천만", BigDecimal.valueOf(10_000_000L), "억", BigDecimal.valueOf(100_000_000L),
            "조", BigDecimal.valueOf(1_000_000_000_000L));
    private static final Map<String, BigDecimal> ENGLISH_UNIT_MULTIPLIER = Map.of(
            "thousand", BigDecimal.valueOf(1_000L), "k", BigDecimal.valueOf(1_000L),
            "million", BigDecimal.valueOf(1_000_000L), "m", BigDecimal.valueOf(1_000_000L),
            "billion", BigDecimal.valueOf(1_000_000_000L), "bn", BigDecimal.valueOf(1_000_000_000L),
            "b", BigDecimal.valueOf(1_000_000_000L), "trillion", BigDecimal.valueOf(1_000_000_000_000L));

    private ScaledNumberGrounding() {
    }

    /**
     * 쓴 글의 한국어 단위 숫자 묶음 처리: 값이 원문에 근거 있으면 글에서 뺀 글, 근거 없으면 묶음 글자를 ungroundedChains 에 담음
     * 근거 있음: 원문에 같은 글자 묶음, 또는 원문 값(숫자·영어 단위·한국어 단위)과 같은 값
     */
    static String removeGroundedKoreanScaledChains(String sourceText, String generatedText, List<String> ungroundedChains) {
        Set<String> sourceValues = toSourceValues(sourceText);
        return KOREAN_SCALED_CHAIN.matcher(generatedText).replaceAll(chainMatch -> {
            String chain = chainMatch.group();
            if (sourceText.contains(chain) || sourceValues.contains(toNormalized(toKoreanChainValue(chain)))) {
                return "";
            }
            ungroundedChains.add(chain);
            return "";
        });
    }

    /**
     * 숫자 그대로 쓴 값이 원문의 영어·한국어 단위 값과 같은지 (원문 "14 Million" > 쓴 글 "14,000,000")
     */
    static boolean isEqualToSourceValue(String sourceText, String numberToken) {
        if (!PLAIN_NUMBER_TOKEN.matcher(numberToken).matches()) {
            return false;
        }
        return toSourceValues(sourceText).contains(toNormalized(toDecimal(numberToken)));
    }

    // 원문에서 읽은 값 모음: 숫자 그대로 + 영어 단위 환산 + 한국어 단위 환산 (같은 값은 하나로, 0 끝자리 정리)
    private static Set<String> toSourceValues(String sourceText) {
        Set<String> sourceValues = new HashSet<>();
        Matcher plainMatcher = PLAIN_NUMBER.matcher(sourceText);
        while (plainMatcher.find()) {
            sourceValues.add(toNormalized(toDecimal(plainMatcher.group())));
        }
        Matcher englishMatcher = ENGLISH_SCALED_NUMBER.matcher(sourceText);
        while (englishMatcher.find()) {
            String unit = (englishMatcher.group(2) != null ? englishMatcher.group(2) : englishMatcher.group(3)).toLowerCase();
            sourceValues.add(toNormalized(toDecimal(englishMatcher.group(1)).multiply(ENGLISH_UNIT_MULTIPLIER.get(unit))));
        }
        Matcher koreanMatcher = KOREAN_SCALED_CHAIN.matcher(sourceText);
        while (koreanMatcher.find()) {
            sourceValues.add(toNormalized(toKoreanChainValue(koreanMatcher.group())));
        }
        return sourceValues;
    }

    // "1억 4천만" > 1억 + 4천만 (묶음 안 부분의 합)
    private static BigDecimal toKoreanChainValue(String chain) {
        BigDecimal chainValue = BigDecimal.ZERO;
        Matcher partMatcher = KOREAN_SCALED_PART.matcher(chain);
        while (partMatcher.find()) {
            chainValue = chainValue.add(toDecimal(partMatcher.group(1)).multiply(KOREAN_UNIT_MULTIPLIER.get(partMatcher.group(2))));
        }
        return chainValue;
    }

    private static BigDecimal toDecimal(String numberText) {
        return new BigDecimal(numberText.replace(",", ""));
    }

    private static String toNormalized(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
