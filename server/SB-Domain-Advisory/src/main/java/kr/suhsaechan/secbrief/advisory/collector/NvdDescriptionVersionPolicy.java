package kr.suhsaechan.secbrief.advisory.collector;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * NVD 영어 설명 > 영향 버전 조건 1개 (순수 함수, 정형 표현만): 예 "< 2.0.2", ">= 12.1, <= 24.0.01"
 * 모호하면 뽑지 않음: 조건이 2개 이상, 조건 밖의 다른 버전 숫자, 버전 뒤에 붙는 갈래 표시(HF3, LTS 등), "2.x" 표기
 * 뽑은 숫자는 설명 글자 그대로 (#286)
 */
public final class NvdDescriptionVersionPolicy {

    // 점이 1개 이상인 버전: 2.0.2, 26.11.09-01, 1.5.3.8, v1.2.0-rc.1 (뒤에 글자·숫자가 더 이어지면 버전으로 보지 않음)
    private static final String VERSION =
            "(?<![A-Za-z0-9._\\-])[vV]?\\d+(?:\\.\\d+)++(?:-(?:\\d+(?![\\d.])|(?:alpha|beta|rc)(?:\\.?\\d+)?))?+(?![A-Za-z0-9_]|\\.[A-Za-z0-9]|-[A-Za-z0-9])";
    private static final String VERSION_WORD = "(?:versions?\\s+|release\\s+)?";
    private static final String BELOW = "(?:before|prior\\s+to|up\\s+to\\s+but\\s+(?:not\\s+including|excluding))";
    private static final String UP_TO_AND_INCLUDING = "up\\s+to\\s*,?\\s*(?:and\\s+)?including\\s*,?";

    // 조건 표현 (앞의 것이 먼저, 겹치는 구간은 한 번만)
    private static final List<Expression> EXPRESSIONS = List.of(
            expression("from\\s+" + VERSION_WORD + "(" + VERSION + ")\\s+(?:to\\s+)?" + BELOW + "\\s+" + VERSION_WORD
                    + "(" + VERSION + ")", match -> ">= " + match.group(1) + ", < " + match.group(2)),
            expression("from\\s+" + VERSION_WORD + "(" + VERSION + ")\\s+(?:through|" + UP_TO_AND_INCLUDING + ")\\s+"
                    + VERSION_WORD + "(" + VERSION + ")", match -> ">= " + match.group(1) + ", <= " + match.group(2)),
            expression("(?:\\b" + BELOW + ")\\s+" + VERSION_WORD + "(" + VERSION + ")", match -> "< " + match.group(1)),
            expression("(?:\\bthrough|\\b" + UP_TO_AND_INCLUDING + ")\\s+" + VERSION_WORD + "(" + VERSION + ")",
                    match -> "<= " + match.group(1)),
            expression("(" + VERSION + ")\\s+(?:and|or)\\s+(?:earlier|prior|below|older)\\b",
                    match -> "<= " + match.group(1)),
            expression("<=\\s*(" + VERSION + ")", match -> "<= " + match.group(1)),
            expression("<(?![=A-Za-z/])\\s*(" + VERSION + ")", match -> "< " + match.group(1)));

    // 설명 안의 버전 모양 전부 (조건 밖에 다른 숫자가 있는지 확인)
    private static final Pattern ANY_VERSION = Pattern.compile("(?<![0-9.])\\d+(?:\\.\\d[0-9A-Za-z]*)+(?:-[0-9A-Za-z]+)*");
    // 갈래 표기: "2.x", "25.07 LTS"
    private static final Pattern WILDCARD_VERSION = Pattern.compile("\\d+\\.(?:x\\b|X\\b|\\*)");
    // 조건 바로 뒤에 붙으면 숫자만으로 경계를 말할 수 없음: "2026.4.1 HF3", "7.0 Update 2", "9.1 (build 5)", ", 2026.1"
    private static final Pattern BOUND_QUALIFIER = Pattern.compile(
            "^\\s*(?:\\(|(?i:HF|SP|patch|update|build|hotfix|LTS|CU|P\\d|R\\d|alpha|beta|rc)\\b|(?i:HF|SP|CU)\\s?\\d|[,/]\\s*(?:and\\s+|or\\s+)?v?\\d)");
    // 상한 앞에 점 없는 하한이 있음: "From version 2025 to before version 2026.3" ("from n/a" 는 하한 없음)
    private static final Pattern UNREAD_LOWER_BOUND = Pattern.compile(
            "(?i)\\b(?:from|since|starting\\s+(?:from|in|with|at))\\s+(?:versions?\\s+|releases?\\s+)?(?!n/a\\b)[A-Za-z]*\\d[0-9A-Za-z.\\-]*\\s*,?\\s*(?:and\\s+)?(?:up\\s+)?(?:to\\s+)?$");
    // CVSS 점수 문구의 숫자는 버전이 아님
    private static final Pattern CVSS_TEXT = Pattern.compile("CVSS(?::|\\s+(?:v(?:ersion)?\\s*)?)\\d\\.\\d(?:\\s+Base\\s+Score\\s+\\d+\\.\\d)?");

    private NvdDescriptionVersionPolicy() {
    }

    /** 설명의 영향 버전 조건, 뽑을 수 없으면 빈 값 */
    public static Optional<String> findAffectedRange(String description) {
        if (description == null || description.isBlank()) {
            return Optional.empty();
        }
        String text = CVSS_TEXT.matcher(description).replaceAll("CVSS");
        if (WILDCARD_VERSION.matcher(text).find()) {
            return Optional.empty();
        }

        // 조건 표현 찾기 (겹치지 않는 구간)
        List<Found> foundList = new ArrayList<>();
        for (Expression expression : EXPRESSIONS) {
            Matcher matcher = expression.pattern().matcher(text);
            while (matcher.find()) {
                int start = matcher.start();
                int end = matcher.end();
                if (foundList.stream().noneMatch(found -> start < found.end() && found.start() < end)) {
                    foundList.add(new Found(start, end, expression.toRange().apply(matcher.toMatchResult())));
                }
            }
        }

        // 조건 1개 (같은 조건 반복은 허용), 뒤에 갈래 표시 없음, 앞에 못 읽은 하한 없음
        Set<String> ranges = new LinkedHashSet<>();
        foundList.forEach(found -> ranges.add(found.range()));
        if (ranges.size() != 1
                || foundList.stream().anyMatch(found -> BOUND_QUALIFIER.matcher(text.substring(found.end())).find()
                || UNREAD_LOWER_BOUND.matcher(text.substring(0, found.start())).find())) {
            return Optional.empty();
        }

        // 조건 밖의 다른 버전 숫자 없음 (경계 값의 반복은 허용: "fixed in 1.2.3")
        String range = ranges.iterator().next();
        Set<String> boundVersions = new LinkedHashSet<>();
        ANY_VERSION.matcher(range).results().map(MatchResult::group).forEach(boundVersions::add);
        boolean hasOtherVersion = ANY_VERSION.matcher(text).results()
                .anyMatch(result -> foundList.stream().noneMatch(
                        found -> result.start() >= found.start() && result.start() < found.end())
                        && !boundVersions.contains(result.group()));
        return hasOtherVersion ? Optional.empty() : Optional.of(range);
    }

    private static Expression expression(String regex, Function<MatchResult, String> toRange) {
        return new Expression(Pattern.compile(regex, Pattern.CASE_INSENSITIVE), toRange);
    }

    private record Expression(Pattern pattern, Function<MatchResult, String> toRange) {
    }

    private record Found(int start, int end, String range) {
    }
}
