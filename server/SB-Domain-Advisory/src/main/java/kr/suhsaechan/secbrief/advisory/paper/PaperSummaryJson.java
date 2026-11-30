package kr.suhsaechan.secbrief.advisory.paper;

import com.fasterxml.jackson.core.JsonProcessingException;
import java.util.Optional;
import kr.suhsaechan.secbrief.common.json.JsonSupport;

/**
 * 논문 요약 <-> 저장 JSON (paper.summary_json 한 곳): 읽기 실패는 요약 없음으로 봄
 */
public final class PaperSummaryJson {

    private PaperSummaryJson() {
    }

    public static String toJson(PaperSummary summary) {
        try {
            return JsonSupport.OBJECT_MAPPER.writeValueAsString(summary);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("paper summary json write failed", exception);
        }
    }

    public static Optional<PaperSummary> fromJson(String summaryJson) {
        if (summaryJson == null || summaryJson.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(JsonSupport.OBJECT_MAPPER.readValue(summaryJson, PaperSummary.class));
        } catch (JsonProcessingException exception) {
            return Optional.empty();
        }
    }
}
