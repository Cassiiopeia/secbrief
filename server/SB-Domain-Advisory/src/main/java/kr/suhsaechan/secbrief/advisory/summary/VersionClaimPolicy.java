package kr.suhsaechan.secbrief.advisory.summary;

import java.util.List;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactLabel;

/**
 * 생성 글의 버전 주장 확인 (순수 함수): 문장은 버전 숫자, 영향 대상 조건은 버전을 말하는 글 전부 (#286)
 */
public final class VersionClaimPolicy {

    // 마디 3개 이상: 2.4.1, 12.2.1.4.0 (사설·예약 IP 주소는 제외)
    private static final Pattern DOTTED_VERSION = Pattern.compile(
            "(?<![\\d.])(?!(?:127|0|10|255|169\\.254|192\\.168)\\.)\\d+(?:\\.\\d+){2,}");
    // 마디 2개 이하: 버전 낱말·경계 낱말·부등호·올리라는 말이 붙은 숫자, "2.x"
    private static final Pattern VERSION_WITH_CONTEXT = Pattern.compile(
            "\\d+\\.\\d+[0-9A-Za-z.\\-]*\\s*(?:버전|이상|초과|이하|미만|이전|부터|까지|으로\\s*(?:올|업|패치))"
                    + "|버전\\s*[vV]?\\d+(?:\\.\\d+|(?=\\s|$))|\\b[vV]\\d+\\.\\d+|\\d+\\.[xX]\\b|[<>]=?\\s*[vV]?\\d+\\.\\d+"
                    + "|\\d+\\s*버전|\\d+(?:으)?로\\s*(?:업데이트|업그레이드)");
    // 조건에서만 막는 글: "버전" 낱말, 점이 있는 숫자("1.04B04"), 숫자 + 경계 낱말, 부등호
    private static final Pattern CONDITION_VERSION_WORDS =
            Pattern.compile("버전|\\d\\.\\d|\\d\\s*(?:이상|초과|이하|미만|이전|부터|까지)|[<>]=?\\s*[vV]?\\d");

    private VersionClaimPolicy() {
    }

    /** 사실 값에 영향 버전 조건이 있는지 (있으면 버전 문장은 서버가 만들고 AI 의 버전 숫자는 받지 않음) */
    public static boolean hasVersionFacts(List<SourceFact> sourceFacts) {
        return sourceFacts.stream().anyMatch(sourceFact -> SourceFactLabel.AFFECTED_VERSION.equals(sourceFact.label())
                && !SourceFactLabel.ABSENT_VALUE.equals(sourceFact.value())
                || SourceFactLabel.AFFECTED_VERSION_RANGE.equals(sourceFact.label()));
    }

    /** 문장에 버전 숫자가 있는지 */
    public static boolean hasVersionNumber(String text) {
        return DOTTED_VERSION.matcher(text).find() || VERSION_WITH_CONTEXT.matcher(text).find();
    }

    /** 영향 대상 조건이 버전을 말하는지 */
    public static boolean isVersionClaim(String detail) {
        return hasVersionNumber(detail) || CONDITION_VERSION_WORDS.matcher(detail).find();
    }
}
