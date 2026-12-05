package kr.suhsaechan.secbrief.advisory.summary;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactLabel;

/**
 * 영향 대상의 버전 경계 (순수 함수): 사실 값의 영향 버전과 대조, 어긋나면 사실 값으로 대체 글 작성
 * 어긋남 3개: 상한이 있는데 하한만 씀, 상한이 있는데 전체 버전이라 씀, 경계 낱말(이상·초과·이하·미만)이 사실 값과 다름
 * 영향 버전 사실 값이 없는 출처는 확인하지 않음
 */
public final class AffectedVersionRangePolicy {

    // 사실 값의 조건 1개: ">= 8.5.0", "< 8.24.10", "= 1.0.0"
    private static final Pattern CONDITION = Pattern.compile("(>=|<=|<|>|=)\\s*([^,\\s]+)");
    // 글의 "버전 + 경계 낱말": "8.5.0 이상", "v9 이후", "3.8.1 버전 미만"
    private static final Pattern WRITTEN_BOUND =
            Pattern.compile("[vV]?(\\d+(?:\\.[0-9A-Za-z-]+)*)\\s*(?:버전\\s*)?(이상|초과|이후|부터|미만|이하)");
    // 글에 상한이 있다는 표시: 낱말, 부등호, 물결 범위
    private static final Pattern UPPER_EXPRESSION = Pattern.compile("미만|이하|이전|까지|<|\\d\\s*[~∼]\\s*[vV]?\\d");
    private static final Pattern EVERY_VERSION = Pattern.compile("(모든|전체)\\s*버전");
    // 상한이 있는 사실 값 앞에서는 쓸 수 없는 말
    private static final Pattern WHOLE_RANGE = Pattern.compile("버전\\s*범위\\s*전체");
    private static final Pattern TRAILING_ZERO_SEGMENTS = Pattern.compile("(\\.0)+$");

    // 걸린 글 조각에 싣는 사실 값 범위 수
    private static final int MAXIMUM_FRAGMENT_RANGE_COUNT = 5;
    private static final String FRAGMENT_RANGE_PREFIX = " / source version ranges: ";
    private static final String FRAGMENT_RANGE_SEPARATOR = "; ";
    // 대체 글: 범위를 다 적을 수 없을 때 (패키지를 특정하지 못함, 조건 길이 상한 초과)
    private static final String FACT_TABLE_DETAIL_FORMAT = "버전 범위 %d개, 사실 값 표 참고";

    private AffectedVersionRangePolicy() {
    }

    /** 어긋난 글 > 고쳐 쓰기에 넘길 조각 (글 + 사실 값 범위), 맞으면 빈 값 */
    public static Optional<String> findMismatchFragment(String affectedText, List<SourceFact> sourceFacts) {
        List<PackageRange> ranges = toPackageRanges(sourceFacts);
        if (ranges.stream().noneMatch(PackageRange::hasUpperBound)) {
            return Optional.empty();
        }
        boolean isMismatched = WHOLE_RANGE.matcher(affectedText).find()
                || isUpperBoundDropped(affectedText, ranges)
                || isBoundWordSwapped(affectedText, ranges);
        if (!isMismatched) {
            return Optional.empty();
        }
        return Optional.of(affectedText + FRAGMENT_RANGE_PREFIX + ranges.stream()
                .limit(MAXIMUM_FRAGMENT_RANGE_COUNT)
                .map(PackageRange::sourceValue)
                .collect(Collectors.joining(FRAGMENT_RANGE_SEPARATOR)));
    }

    /** 사실 값 > 영향 조건 글 ("8.5.0 이상 8.24.10 미만, ..."), 대상 이름과 맞는 패키지의 범위만 */
    public static String toRangeDetail(String target, List<SourceFact> sourceFacts) {
        List<PackageRange> ranges = toPackageRanges(sourceFacts);
        String lowerTarget = target.toLowerCase(Locale.ROOT);
        List<PackageRange> targetRanges = ranges.stream()
                .filter(range -> !range.packageName().isEmpty() && lowerTarget.contains(range.packageName()))
                .toList();
        boolean isSinglePackage = ranges.stream().map(PackageRange::packageName).distinct().count() == 1;
        List<PackageRange> writtenRanges = targetRanges.isEmpty() && isSinglePackage ? ranges : targetRanges;
        String detail = writtenRanges.stream().map(PackageRange::toKorean).distinct().collect(Collectors.joining(", "));
        return detail.isEmpty() || detail.length() > ArticleSummaryPolicy.MAXIMUM_AFFECTED_DETAIL_LENGTH
                ? FACT_TABLE_DETAIL_FORMAT.formatted(ranges.size())
                : detail;
    }

    // 상한 표시가 없는 글: 전체 버전이라 쓰거나, 하한으로 쓴 버전의 사실 값 범위가 모두 상한을 가짐
    private static boolean isUpperBoundDropped(String affectedText, List<PackageRange> ranges) {
        if (UPPER_EXPRESSION.matcher(affectedText).find()) {
            return false;
        }
        if (EVERY_VERSION.matcher(affectedText).find()) {
            return true;
        }
        Matcher writtenBound = WRITTEN_BOUND.matcher(affectedText);
        while (writtenBound.find()) {
            String version = toComparableVersion(writtenBound.group(1));
            List<PackageRange> startingRanges = ranges.stream().filter(range -> range.startsAt(version)).toList();
            // 하한이 같은 범위가 없으면 전체 범위로 판단
            if ((startingRanges.isEmpty() ? ranges : startingRanges).stream().allMatch(PackageRange::hasUpperBound)) {
                return true;
            }
        }
        return false;
    }

    // 사실 값에 있는 버전인데 경계 낱말이 어느 조건과도 맞지 않음 (예: "< 8.24.10" 을 "8.24.10 이하" 로 씀)
    private static boolean isBoundWordSwapped(String affectedText, List<PackageRange> ranges) {
        Matcher writtenBound = WRITTEN_BOUND.matcher(affectedText);
        while (writtenBound.find()) {
            String version = toComparableVersion(writtenBound.group(1));
            String operator = switch (writtenBound.group(2)) {
                case "이상" -> ">=";
                case "초과" -> ">";
                case "이하" -> "<=";
                case "미만" -> "<";
                default -> null;
            };
            List<Condition> sameVersionConditions = ranges.stream()
                    .flatMap(range -> range.conditions().stream())
                    .filter(condition -> !condition.operator().equals("=") && condition.version().equals(version))
                    .toList();
            if (operator != null && !sameVersionConditions.isEmpty()
                    && sameVersionConditions.stream().noneMatch(condition -> condition.operator().equals(operator))) {
                return true;
            }
        }
        return false;
    }

    // 사실 값 목록 > 패키지별 영향 버전 범위 (패키지 라벨 다음에 오는 영향 버전, "원문에 없음" 제외)
    private static List<PackageRange> toPackageRanges(List<SourceFact> sourceFacts) {
        List<PackageRange> ranges = new ArrayList<>();
        String packageName = "";
        for (SourceFact sourceFact : sourceFacts) {
            if (SourceFactLabel.AFFECTED_PACKAGE.equals(sourceFact.label())) {
                packageName = sourceFact.value().split(" \\(", 2)[0].toLowerCase(Locale.ROOT);
            } else if (SourceFactLabel.AFFECTED_VERSION.equals(sourceFact.label())) {
                List<Condition> conditions = CONDITION.matcher(sourceFact.value()).results()
                        .map(result -> new Condition(result.group(1), toComparableVersion(result.group(2)),
                                result.group(2)))
                        .toList();
                if (!conditions.isEmpty()) {
                    ranges.add(new PackageRange(packageName, sourceFact.value(), conditions));
                }
            }
        }
        return ranges;
    }

    // 비교용 버전: 앞의 v 와 뒤의 ".0" 마디를 뗌 ("v9" <-> "9.0.0")
    private static String toComparableVersion(String version) {
        String bareVersion = version.startsWith("v") || version.startsWith("V") ? version.substring(1) : version;
        return TRAILING_ZERO_SEGMENTS.matcher(bareVersion).replaceFirst("");
    }

    private record Condition(String operator, String version, String writtenVersion) {

        private String toKorean() {
            return switch (operator) {
                case ">=" -> writtenVersion + " 이상";
                case ">" -> writtenVersion + " 초과";
                case "<=" -> writtenVersion + " 이하";
                case "<" -> writtenVersion + " 미만";
                default -> writtenVersion;
            };
        }
    }

    private record PackageRange(String packageName, String sourceValue, List<Condition> conditions) {

        // "=" 한 버전도 닫힌 범위
        private boolean hasUpperBound() {
            return conditions.stream().anyMatch(condition -> !condition.operator().startsWith(">"));
        }

        private boolean startsAt(String version) {
            return conditions.stream()
                    .anyMatch(condition -> condition.operator().startsWith(">") && condition.version().equals(version));
        }

        private String toKorean() {
            return conditions.stream().map(Condition::toKorean).collect(Collectors.joining(" "));
        }
    }
}
