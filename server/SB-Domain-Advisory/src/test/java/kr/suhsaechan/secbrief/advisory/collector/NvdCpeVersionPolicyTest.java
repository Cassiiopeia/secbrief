package kr.suhsaechan.secbrief.advisory.collector;

import static kr.suhsaechan.secbrief.common.json.JsonSupport.OBJECT_MAPPER;
import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.core.JsonProcessingException;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * CPE > 제품별 영향 버전 조건: 경계·낱개 버전만, 말할 수 없는 제품은 싣지 않음
 */
class NvdCpeVersionPolicyTest {

    @Test
    void writesBoundsAndExactVersionsPerProduct() throws JsonProcessingException {
        assertThat(rows(
                match("cpe:2.3:o:fortinet:fortios:*:*:*:*:*:*:*:*", "\"versionStartIncluding\":\"7.0.0\",\"versionEndExcluding\":\"7.0.5\","),
                match("cpe:2.3:a:example:hub:1.2:*:*:*:*:*:*:*", "")))
                .containsExactly("fortinet fortios: >= 7.0.0, < 7.0.5", "example hub: = 1.2");
    }

    @Test
    void dropsProductsThatCannotBeStated() throws JsonProcessingException {
        assertThat(rows(
                match("cpe:2.3:a:example:all:*:*:*:*:*:*:*:*", ""),
                match("cpe:2.3:a:example:beta:2.0:beta1:*:*:*:*:*:*", "")))
                .isEmpty();
    }

    @Test
    void writesNothingWhenRowsWouldBeCut() throws JsonProcessingException {
        String[] matches = java.util.stream.IntStream.range(0, 9)
                .mapToObj(index -> match("cpe:2.3:a:example:product" + index + ":*:*:*:*:*:*:*:*", "\"versionEndExcluding\":\"2.0\","))
                .toArray(String[]::new);

        assertThat(rows(matches)).isEmpty();
    }

    private static String match(String criteria, String bounds) {
        return "{\"vulnerable\":true," + bounds + "\"criteria\":\"" + criteria + "\"}";
    }

    private static java.util.List<String> rows(String... matches) throws JsonProcessingException {
        String json = "[{\"nodes\":[{\"cpeMatch\":[" + Arrays.stream(matches).collect(Collectors.joining(",")) + "]}]}]";
        return NvdCpeVersionPolicy.toAffectedRangeRows(OBJECT_MAPPER.readTree(json));
    }
}
