package kr.suhsaechan.secbrief.advisory.collector;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * NVD configurations CPE > 제품별 영향 버전 조건 (순수 함수): "fortinet fortios: >= 7.0.0, < 7.0.5"
 * 싣지 않는 제품: 버전 경계 없는 전체(*), update 값이 있는 버전, 낱개 버전 6개 이상. 전체 줄이 8개를 넘으면 아무것도 싣지 않음
 */
public final class NvdCpeVersionPolicy {

    private static final String PRODUCT_SEPARATOR = ": ";
    // 제품 1개의 낱개 버전 상한
    private static final int MAXIMUM_EXACT_VERSION_COUNT = 5;
    // 기사 1건의 줄 상한 (일부만 실으면 영향 범위가 좁아 보이므로 넘으면 전부 버림)
    private static final int MAXIMUM_ROW_COUNT = 8;
    // cpe:2.3:{part}:{vendor}:{product}:{version}:{update}
    private static final int VENDOR_INDEX = 3;
    private static final int PRODUCT_INDEX = 4;
    private static final int VERSION_INDEX = 5;
    private static final int UPDATE_INDEX = 6;

    private NvdCpeVersionPolicy() {
    }

    /** "제품: 조건" 줄 목록 (뽑을 것이 없으면 빈 목록) */
    public static List<String> toAffectedRangeRows(JsonNode configurations) {
        Map<String, Set<String>> rangesByProduct = new LinkedHashMap<>();
        Set<String> exactVersions = new LinkedHashSet<>();
        Set<String> unclearProducts = new LinkedHashSet<>();
        for (JsonNode configuration : configurations) {
            for (JsonNode node : configuration.path("nodes")) {
                for (JsonNode cpeMatch : node.path("cpeMatch")) {
                    String[] cpeParts = cpeMatch.path("criteria").asText("").split(":");
                    if (!cpeMatch.path("vulnerable").asBoolean(false) || cpeParts.length <= UPDATE_INDEX) {
                        continue;
                    }
                    String product = (cpeParts[VENDOR_INDEX] + " " + cpeParts[PRODUCT_INDEX])
                            .replace('_', ' ').replace("\\", "").strip();
                    String range = toRange(cpeMatch);
                    if (range.isEmpty()) {
                        String version = cpeParts[VERSION_INDEX];
                        if (!isPlainValue(version) || isGivenValue(cpeParts[UPDATE_INDEX])) {
                            unclearProducts.add(product);
                            continue;
                        }
                        range = "= " + version;
                        exactVersions.add(product + PRODUCT_SEPARATOR + range);
                    }
                    rangesByProduct.computeIfAbsent(product, key -> new LinkedHashSet<>()).add(range);
                }
            }
        }

        List<String> rows = new ArrayList<>();
        rangesByProduct.forEach((product, ranges) -> {
            long exactCount = exactVersions.stream().filter(row -> row.startsWith(product + PRODUCT_SEPARATOR)).count();
            if (!unclearProducts.contains(product) && exactCount <= MAXIMUM_EXACT_VERSION_COUNT) {
                ranges.forEach(range -> rows.add(product + PRODUCT_SEPARATOR + range));
            }
        });
        return rows.size() > MAXIMUM_ROW_COUNT ? List.of() : rows;
    }

    // versionStart*, versionEnd* > ">= a, < b" (경계가 없으면 빈 글)
    private static String toRange(JsonNode cpeMatch) {
        List<String> conditions = new ArrayList<>();
        addCondition(conditions, ">= ", cpeMatch.path("versionStartIncluding").asText(""));
        addCondition(conditions, "> ", cpeMatch.path("versionStartExcluding").asText(""));
        addCondition(conditions, "<= ", cpeMatch.path("versionEndIncluding").asText(""));
        addCondition(conditions, "< ", cpeMatch.path("versionEndExcluding").asText(""));
        return String.join(", ", conditions);
    }

    private static void addCondition(List<String> conditions, String operator, String version) {
        if (!version.isBlank()) {
            conditions.add(operator + version.strip());
        }
    }

    // "*"(전체), "-"(해당 없음)가 아닌 값
    private static boolean isGivenValue(String cpeValue) {
        return !cpeValue.equals("*") && !cpeValue.equals("-");
    }

    // 낱개 버전으로 그대로 실을 수 있는 값 (escape 글자가 있으면 제외)
    private static boolean isPlainValue(String version) {
        return isGivenValue(version) && !version.contains("\\");
    }
}
