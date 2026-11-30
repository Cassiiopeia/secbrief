package kr.suhsaechan.secbrief.web.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * 서버 <-> 앱 API 모양 계약 비교 (예시 원본 src/test/resources/contract/*.json, 앱 api-shape-contract.test.ts 가 같은 파일을 읽음)
 */
public final class ContractShapes {

    private ContractShapes() {
    }

    public static JsonNode readContract(ObjectMapper objectMapper, String fileName) throws IOException {
        try (InputStream contract = ContractShapes.class.getResourceAsStream("/contract/" + fileName)) {
            return objectMapper.readTree(contract);
        }
    }

    /** 키 모양 비교: 객체는 키 집합이 같아야 함, 배열은 둘 다 비지 않았으면 첫 원소끼리 (값은 비교하지 않음) */
    public static void assertSameShape(JsonNode actual, JsonNode contract) {
        assertSameShape(actual, contract, "$");
    }

    private static void assertSameShape(JsonNode actual, JsonNode contract, String path) {
        if (contract.isObject()) {
            assertThat(new TreeSet<>(toFieldNames(actual))).as(path).isEqualTo(new TreeSet<>(toFieldNames(contract)));
            contract.fieldNames().forEachRemaining(name -> {
                if (!contract.path(name).isNull() && !actual.path(name).isNull()) {
                    assertSameShape(actual.path(name), contract.path(name), path + "." + name);
                }
            });
        } else if (contract.isArray() && !contract.isEmpty() && !actual.isEmpty()) {
            assertSameShape(actual.get(0), contract.get(0), path + "[0]");
        }
    }

    private static List<String> toFieldNames(JsonNode node) {
        List<String> names = new ArrayList<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }
}
