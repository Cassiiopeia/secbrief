package kr.suhsaechan.secbrief.advisory.summary;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactLabel;

/**
 * 영향 대상의 버전 경계 (순수 함수): 사실 값의 영향 버전과 대조, 어긋나면 사실 값으로 대체 글 작성
 * 어긋남 4개: 상한이 있는데 하한만 씀, 상한이 있는데 전체 버전이라 씀, 경계 낱말(이상·초과·이하·미만)이 사실 값과 다름,
 * 경계를 쓴 글에 사실 값의 상한 숫자(또는 "조치 버전 미만")가 없음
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

    // 버전 경계를 말하는 글: 숫자·"버전"·"패치"·"수정" 뒤의 경계 낱말, 부등호, 물결 범위 ("이상 동작" 같은 낱말은 제외)
    private static final Pattern BOUND_EXPRESSION = Pattern.compile(
            "(\\d[0-9A-Za-z.\\-]*|버전|패치|수정)\\s*(?:버전\\s*)?(이상|초과|이후|부터|미만|이하|이전|까지)|[<>]|\\d\\s*[~∼]\\s*[vV]?\\d");
    private static final Pattern VERSION_TOKEN = Pattern.compile("\\d+(?:\\.[0-9A-Za-z-]+)*");
    // Go 커밋 기반 버전 (시각 14자리-해시 12자리): 글에 옮겨 쓸 수 없어 숫자를 요구하지 않음
    private static final Pattern COMMIT_BASED_VERSION = Pattern.compile("\\d{14}-[0-9a-f]{12}");
    // Go 모듈 경로 끝의 주 버전 마디 ("/v3")
    private static final Pattern MAJOR_VERSION_SEGMENT = Pattern.compile("v\\d+");
    private static final int MINIMUM_SHORT_NAME_LENGTH = 3;
    private static final List<String> LOWER_BOUND_WORDS = List.of("이상", "초과", "이후", "부터");
    // 대체 글의 표시 (숫자 대신 표를 가리킴)
    private static final String FACT_TABLE_POINTER = "사실 값 표";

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
                || isBoundWordSwapped(affectedText, ranges)
                || isUpperNumberMissing(affectedText, ranges);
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

    // 경계를 쓴 글인데 상한 숫자가 없음: 하한으로 쓴 버전의 범위 우선, 없으면 글이 가리키는 패키지의 범위 전부
    private static boolean isUpperNumberMissing(String affectedText, List<PackageRange> ranges) {
        if (!BOUND_EXPRESSION.matcher(affectedText).find() || affectedText.contains(FACT_TABLE_POINTER)) {
            return false;
        }
        Set<String> writtenVersions = VERSION_TOKEN.matcher(affectedText).results()
                .map(result -> toComparableVersion(result.group()))
                .collect(Collectors.toSet());
        List<PackageRange> namedRanges = findNamedRanges(affectedText, ranges);
        boolean isLowerBoundMatched = false;
        Matcher writtenBound = WRITTEN_BOUND.matcher(affectedText);
        while (writtenBound.find()) {
            if (!LOWER_BOUND_WORDS.contains(writtenBound.group(2))) {
                continue;
            }
            String version = toComparableVersion(writtenBound.group(1));
            List<PackageRange> startingRanges = (namedRanges.isEmpty() ? ranges : namedRanges).stream()
                    .filter(range -> range.startsAt(version))
                    .toList();
            if (!startingRanges.isEmpty()) {
                isLowerBoundMatched = true;
                if (isEveryUpperNumberAbsent(affectedText, writtenVersions, startingRanges)) {
                    return true;
                }
            }
        }
        return !isLowerBoundMatched && !namedRanges.isEmpty()
                && isEveryUpperNumberAbsent(affectedText, writtenVersions, namedRanges);
    }

    // 모두 상한 숫자를 요구하는 범위이고, 그중 어느 것의 상한도 글에 없음
    private static boolean isEveryUpperNumberAbsent(String affectedText, Set<String> writtenVersions,
                                                    List<PackageRange> ranges) {
        return ranges.stream().allMatch(PackageRange::requiresUpperNumber)
                && ranges.stream().noneMatch(range -> range.isUpperNumberWritten(affectedText, writtenVersions));
    }

    // 글이 가리키는 패키지의 범위: 전체 이름이나 짧은 이름이 글에 있음, 없으면 패키지가 하나일 때만 전부
    private static List<PackageRange> findNamedRanges(String affectedText, List<PackageRange> ranges) {
        String lowerText = affectedText.toLowerCase(Locale.ROOT);
        List<PackageRange> namedRanges = ranges.stream()
                .filter(range -> isNamed(lowerText, range.packageName()))
                .toList();
        boolean isSinglePackage = ranges.stream().map(PackageRange::packageName).distinct().count() == 1;
        return namedRanges.isEmpty() && isSinglePackage ? ranges : namedRanges;
    }

    private static boolean isNamed(String lowerText, String packageName) {
        if (packageName.isEmpty()) {
            return false;
        }
        String shortName = Arrays.stream(packageName.split("[/:]"))
                .filter(segment -> !MAJOR_VERSION_SEGMENT.matcher(segment).matches())
                .reduce((first, second) -> second)
                .orElse(packageName);
        return lowerText.contains(packageName)
                || shortName.length() >= MINIMUM_SHORT_NAME_LENGTH && lowerText.contains(shortName);
    }

    // 사실 값 목록 > 패키지별 영향 버전 범위 (패키지 라벨 다음에 오는 영향 버전, "원문에 없음" 제외)
    static List<PackageRange> toPackageRanges(List<SourceFact> sourceFacts) {
        List<PackageRange> ranges = new ArrayList<>();
        String packageName = "";
        // 지금 패키지 묶음의 마지막 범위 (조치 버전을 붙일 자리), 없으면 -1
        int lastRangeIndex = -1;
        for (SourceFact sourceFact : sourceFacts) {
            if (SourceFactLabel.AFFECTED_PACKAGE.equals(sourceFact.label())) {
                packageName = sourceFact.value().split(" \\(", 2)[0].toLowerCase(Locale.ROOT);
                lastRangeIndex = -1;
            } else if (SourceFactLabel.AFFECTED_VERSION.equals(sourceFact.label())) {
                List<Condition> conditions = toConditions(sourceFact.value());
                if (!conditions.isEmpty()) {
                    ranges.add(new PackageRange(packageName, sourceFact.value(), conditions, ""));
                    lastRangeIndex = ranges.size() - 1;
                }
            } else if (SourceFactLabel.PATCHED_VERSION.equals(sourceFact.label()) && lastRangeIndex >= 0
                    && !SourceFactLabel.ABSENT_VALUE.equals(sourceFact.value())) {
                ranges.set(lastRangeIndex, ranges.get(lastRangeIndex).withPatchedVersion(toComparableVersion(sourceFact.value())));
            }
        }
        return ranges;
    }

    // 조건 글 ">= 8.5.0, < 8.24.10" > 조건 목록
    static List<Condition> toConditions(String rangeValue) {
        return CONDITION.matcher(rangeValue).results()
                .map(result -> new Condition(result.group(1), toComparableVersion(result.group(2)), result.group(2)))
                .toList();
    }

    // 비교용 버전: 앞의 v 와 뒤의 ".0" 마디를 뗌 ("v9" <-> "9.0.0")
    private static String toComparableVersion(String version) {
        String bareVersion = version.startsWith("v") || version.startsWith("V") ? version.substring(1) : version;
        return TRAILING_ZERO_SEGMENTS.matcher(bareVersion).replaceFirst("");
    }

    record Condition(String operator, String version, String writtenVersion) {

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

    record PackageRange(String packageName, String sourceValue, List<Condition> conditions, String patchedVersion) {

        private PackageRange withPatchedVersion(String version) {
            return new PackageRange(packageName, sourceValue, conditions, version);
        }

        private boolean requiresUpperNumber() {
            return hasUpperBound() && !COMMIT_BASED_VERSION.matcher(sourceValue).find();
        }

        // 상한 숫자가 글에 있음: 사실 값의 상한, 또는 "조치 버전 미만·이전"
        private boolean isUpperNumberWritten(String affectedText, Set<String> writtenVersions) {
            boolean isUpperConditionWritten = conditions.stream()
                    .anyMatch(condition -> !condition.operator().startsWith(">") && writtenVersions.contains(condition.version()));
            return isUpperConditionWritten || !patchedVersion.isEmpty() && Pattern
                    .compile("(?<![0-9.])" + Pattern.quote(patchedVersion) + "(\\.0)*\\s*(?:버전\\s*)?(미만|이전|전까지)")
                    .matcher(affectedText).find();
        }

        // "=" 한 버전도 닫힌 범위
        private boolean hasUpperBound() {
            return conditions.stream().anyMatch(condition -> !condition.operator().startsWith(">"));
        }

        private boolean startsAt(String version) {
            return conditions.stream()
                    .anyMatch(condition -> condition.operator().startsWith(">") && condition.version().equals(version));
        }

        String toKorean() {
            return conditions.stream().map(Condition::toKorean).collect(Collectors.joining(" "));
        }
    }
}
