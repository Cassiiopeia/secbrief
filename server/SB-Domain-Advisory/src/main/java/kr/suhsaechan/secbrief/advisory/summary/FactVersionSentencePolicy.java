package kr.suhsaechan.secbrief.advisory.summary;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactLabel;
import kr.suhsaechan.secbrief.advisory.summary.AffectedVersionRangePolicy.PackageRange;

/**
 * 브리핑의 버전 문장 (순수 함수, AI 안 씀): 사실 값 > 영향 대상 조건 + 조치 버전 대응 (#286)
 * 영향 대상: 이름이 맞는 범위(대상과 제품이 하나씩이면 그 범위), 범위를 못 만들면 AI 조건(쓸 때 원문 숫자 근거를 확인한 글), 그것도 없으면 원문 확인 안내
 * 사실 값이 없는 출처(KISA, 언론, 공급사 공지)의 브리핑은 그대로 둠
 */
public final class FactVersionSentencePolicy {

    // 사실 값에서 버전을 알 수 없을 때의 조건 (앱 상세에 원문 링크가 함께 보임)
    public static final String CHECK_SOURCE_DETAIL = "버전은 원문에서 확인해 주세요";
    private static final String FACT_TABLE_DETAIL_FORMAT = "버전 범위 %d개, 사실 값 표 참고";
    private static final String CONDITION_SEPARATOR = " · ";
    private static final String PRODUCT_SEPARATOR = ": ";
    private static final String PATCH_ACTION_FORMAT = "%s: %s 버전으로 올리세요.";
    private static final String PATCH_TABLE_ACTION = "패키지별 조치 버전을 사실 값 표에서 확인해 올리세요.";
    private static final int MAXIMUM_PATCH_ACTION_COUNT = 2;
    // 이름 비교에 쓰는 가장 짧은 글자 수
    private static final int MINIMUM_NAME_LENGTH = 3;
    private static final Pattern NOT_NAME_CHARACTER = Pattern.compile("[^a-z0-9가-힣]");
    // 다른 제품의 바탕이 되는 이름: 이름 없는 범위를 이 대상에 붙이지 않음 (플러그인 버전이 본체 버전이 되지 않게)
    private static final Set<String> PLATFORM_NAMES = Set.of("wordpress", "windows", "linux", "android", "php", "java");

    private FactVersionSentencePolicy() {
    }

    /** 저장된 브리핑 > 화면에 보일 브리핑 */
    public static ArticleBrief toDisplayBrief(ArticleBrief brief, List<SourceFact> sourceFacts) {
        if (sourceFacts.isEmpty()) {
            return brief;
        }
        List<PackageRange> ranges = toRanges(sourceFacts);
        List<AffectedTarget> displayTargets = brief.affected().stream()
                .map(target -> toDisplayTarget(target, ranges, brief.affected().size(), sourceFacts))
                .toList();
        return new ArticleBrief(brief.oneLine(), brief.whatHappened(), brief.whyItMatters(), displayTargets,
                toDisplayActions(brief.actions(), sourceFacts));
    }

    // 범위: GitHub 권고의 패키지별 영향 버전 우선, 없으면 NVD 영향 버전 범위
    private static List<PackageRange> toRanges(List<SourceFact> sourceFacts) {
        List<PackageRange> packageRanges = AffectedVersionRangePolicy.toPackageRanges(sourceFacts);
        if (!packageRanges.isEmpty()) {
            return packageRanges;
        }
        return sourceFacts.stream()
                .filter(sourceFact -> SourceFactLabel.AFFECTED_VERSION_RANGE.equals(sourceFact.label()))
                .map(sourceFact -> toProductRange(sourceFact.value()))
                .filter(range -> !range.conditions().isEmpty())
                .toList();
    }

    // "fortinet fortios: >= 7.0.0, < 7.0.5" (설명에서 뽑은 값은 제품 이름 없음)
    private static PackageRange toProductRange(String value) {
        int separatorIndex = value.indexOf(PRODUCT_SEPARATOR);
        String product = separatorIndex < 0 ? "" : value.substring(0, separatorIndex).toLowerCase(Locale.ROOT);
        String range = separatorIndex < 0 ? value : value.substring(separatorIndex + PRODUCT_SEPARATOR.length());
        return new PackageRange(product, range, AffectedVersionRangePolicy.toConditions(range), "");
    }

    private static AffectedTarget toDisplayTarget(AffectedTarget affectedTarget, List<PackageRange> ranges, int targetCount,
                                                  List<SourceFact> sourceFacts) {
        List<PackageRange> targetRanges = findTargetRanges(affectedTarget.target(), ranges, targetCount);
        if (targetRanges.isEmpty()) {
            return new AffectedTarget(affectedTarget.target(), toWrittenDetail(affectedTarget, sourceFacts));
        }
        String condition = affectedTarget.detail() == null || VersionClaimPolicy.isVersionClaim(affectedTarget.detail())
                ? null : affectedTarget.detail();
        String rangeText = targetRanges.stream().map(PackageRange::toKorean).distinct().collect(Collectors.joining(", "));
        if (rangeText.length() > ArticleSummaryPolicy.MAXIMUM_AFFECTED_DETAIL_LENGTH) {
            rangeText = FACT_TABLE_DETAIL_FORMAT.formatted(targetRanges.size());
        }
        String withCondition = condition == null ? rangeText : rangeText + CONDITION_SEPARATOR + condition;
        return new AffectedTarget(affectedTarget.target(),
                withCondition.length() > ArticleSummaryPolicy.MAXIMUM_AFFECTED_DETAIL_LENGTH ? rangeText : withCondition);
    }

    // 범위를 못 만든 대상: AI 조건 그대로, 비었거나 사실 값의 버전 경계와 어긋나면 원문 확인 안내
    private static String toWrittenDetail(AffectedTarget affectedTarget, List<SourceFact> sourceFacts) {
        boolean isUsable = affectedTarget.detail() != null && AffectedVersionRangePolicy
                .findMismatchFragment(affectedTarget.toLegacyKeyPoint(), sourceFacts).isEmpty();
        return isUsable ? affectedTarget.detail() : CHECK_SOURCE_DETAIL;
    }

    // 대상의 범위: 이름이 맞는 제품, 없으면 대상 1개 + 제품 1개일 때만
    private static List<PackageRange> findTargetRanges(String target, List<PackageRange> ranges, int targetCount) {
        List<PackageRange> namedRanges = ranges.stream()
                .filter(range -> isSameProduct(target, range.packageName()))
                .toList();
        if (!namedRanges.isEmpty()) {
            return namedRanges;
        }
        boolean isOnlyPair = targetCount == 1
                && ranges.stream().map(PackageRange::packageName).distinct().count() == 1
                && !PLATFORM_NAMES.contains(toName(target));
        return isOnlyPair ? ranges : List.of();
    }

    // 같은 제품: 전체 이름, 경로 끝 이름("istio.io/istio"), 제조사를 뗀 이름("fortinet fortios" > "fortios")
    private static boolean isSameProduct(String target, String packageName) {
        if (packageName.isEmpty()) {
            return false;
        }
        String targetName = toName(target);
        String[] pathSegments = packageName.split("[/:]");
        String[] words = packageName.split(" ");
        List<String> candidates = new ArrayList<>(List.of(packageName, pathSegments[pathSegments.length - 1]));
        for (int index = 1; index < words.length; index++) {
            candidates.add(String.join(" ", Arrays.copyOfRange(words, index, words.length)));
        }
        return candidates.stream().anyMatch(candidate -> {
            String name = toName(candidate);
            boolean isMultiWord = candidate.contains(" ");
            return name.length() >= MINIMUM_NAME_LENGTH
                    && (targetName.equals(name) || isMultiWord && targetName.endsWith(name));
        });
    }

    private static String toName(String text) {
        return NOT_NAME_CHARACTER.matcher(text.toLowerCase(Locale.ROOT)).replaceAll("");
    }

    // 조치 버전 사실 값이 있으면: 서버 문장 + AI 대응 중 버전 숫자 없는 것, 없으면 그대로
    private static List<String> toDisplayActions(List<String> actions, List<SourceFact> sourceFacts) {
        Map<String, Set<String>> patchedVersions = toPatchedVersions(sourceFacts);
        if (patchedVersions.isEmpty()) {
            return actions;
        }
        List<String> patchActions = patchedVersions.entrySet().stream()
                .map(entry -> PATCH_ACTION_FORMAT.formatted(entry.getKey(), String.join(", ", entry.getValue())))
                .toList();
        boolean isTooLong = patchActions.size() > MAXIMUM_PATCH_ACTION_COUNT || patchActions.stream()
                .anyMatch(action -> action.length() > ArticleSummaryPolicy.MAXIMUM_ACTION_LENGTH);
        List<String> displayActions = new ArrayList<>(isTooLong ? List.of(PATCH_TABLE_ACTION) : patchActions);
        actions.stream().filter(action -> !VersionClaimPolicy.hasVersionNumber(action)).forEach(displayActions::add);
        return displayActions.stream().limit(ArticleSummaryPolicy.MAXIMUM_ACTION_COUNT).toList();
    }

    // 패키지 이름 > 조치 버전들 ("원문에 없음" 제외)
    private static Map<String, Set<String>> toPatchedVersions(List<SourceFact> sourceFacts) {
        Map<String, Set<String>> patchedVersions = new LinkedHashMap<>();
        String packageName = "";
        for (SourceFact sourceFact : sourceFacts) {
            if (SourceFactLabel.AFFECTED_PACKAGE.equals(sourceFact.label())) {
                packageName = sourceFact.value().split(" \\(", 2)[0];
            } else if (SourceFactLabel.PATCHED_VERSION.equals(sourceFact.label()) && !packageName.isEmpty()
                    && !SourceFactLabel.ABSENT_VALUE.equals(sourceFact.value())) {
                patchedVersions.computeIfAbsent(packageName, key -> new LinkedHashSet<>()).add(sourceFact.value());
            }
        }
        return patchedVersions;
    }
}
