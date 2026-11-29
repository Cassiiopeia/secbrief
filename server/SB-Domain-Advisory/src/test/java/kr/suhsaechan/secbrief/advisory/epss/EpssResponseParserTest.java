package kr.suhsaechan.secbrief.advisory.epss;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.LocalDate;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import org.junit.jupiter.api.Test;

/**
 * FIRST EPSS 응답: 원문 값 그대로, 0~1 밖·깨진 항목은 버림, data 가 없으면 FEED_PARSE_ERROR (응답 모양은 2026-11-29 실제 호출 기준)
 */
class EpssResponseParserTest {

    @Test
    void keepsSourceValuesAndDropsBrokenEntries() {
        String response = """
                {"status":"OK","status-code":200,"version":"1.0","total":4,"offset":0,"limit":100,
                 "data":[{"cve":"CVE-2026-97180","epss":"0.028610000","percentile":"0.874980000","date":"2026-11-28"},
                         {"cve":"CVE-2026-1","epss":"1.5","percentile":"0.1","date":"2026-11-28"},
                         {"cve":"CVE-2026-2","epss":"abc","percentile":"0.1","date":"2026-11-28"},
                         {"cve":"CVE-2026-3","epss":"0.1","percentile":"0.1","date":"not-a-date"}]}""";

        assertThat(EpssResponseParser.parse(response.getBytes(UTF_8)))
                .extracting(EpssScore::cveId, EpssScore::score, EpssScore::percentile, EpssScore::scoredOn)
                .containsExactly(tuple("CVE-2026-97180", new BigDecimal("0.028610000"), new BigDecimal("0.874980000"),
                        LocalDate.parse("2026-11-28")));
    }

    @Test
    void rejectsResponseWithoutDataArray() {
        assertThatThrownBy(() -> EpssResponseParser.parse("{\"status\":\"error\"}".getBytes(UTF_8)))
                .isInstanceOf(CustomException.class);
    }
}
