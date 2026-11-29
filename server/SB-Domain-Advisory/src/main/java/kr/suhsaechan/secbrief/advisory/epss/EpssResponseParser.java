package kr.suhsaechan.secbrief.advisory.epss;

import static kr.suhsaechan.secbrief.common.json.JsonSupport.OBJECT_MAPPER;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;

/**
 * FIRST EPSS API 응답 파싱: data[{cve, epss, percentile, date}] > EpssScore 목록
 * 값이 0~1 밖이거나 숫자·날짜가 깨진 항목은 버림 (지어내지 않음), data 배열이 없으면 FEED_PARSE_ERROR
 */
public final class EpssResponseParser {

    private EpssResponseParser() {
    }

    public static List<EpssScore> parse(byte[] responseBytes) {
        JsonNode scoreEntries = readRoot(responseBytes).path("data");
        if (!scoreEntries.isArray()) {
            throw new CustomException(ErrorCode.FEED_PARSE_ERROR, "epss data array is missing");
        }
        List<EpssScore> scores = new ArrayList<>();
        for (JsonNode entry : scoreEntries) {
            String cveId = entry.path("cve").asText("").strip();
            BigDecimal score = toProbability(entry.path("epss").asText(""));
            BigDecimal percentile = toProbability(entry.path("percentile").asText(""));
            LocalDate scoredOn = toDate(entry.path("date").asText(""));
            if (!cveId.isEmpty() && score != null && percentile != null && scoredOn != null) {
                scores.add(new EpssScore(cveId, score, percentile, scoredOn));
            }
        }
        return scores;
    }

    private static JsonNode readRoot(byte[] responseBytes) {
        try {
            return OBJECT_MAPPER.readTree(responseBytes);
        } catch (IOException exception) {
            throw new CustomException(ErrorCode.FEED_PARSE_ERROR, exception);
        }
    }

    // "0.028610000" > 0.02861 (0~1 밖·숫자 아님은 null)
    private static BigDecimal toProbability(String text) {
        try {
            BigDecimal probability = new BigDecimal(text.strip());
            boolean isWithinRange = probability.signum() >= 0 && probability.compareTo(BigDecimal.ONE) <= 0;
            return isWithinRange ? probability : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static LocalDate toDate(String text) {
        try {
            return LocalDate.parse(text.strip());
        } catch (DateTimeParseException exception) {
            return null;
        }
    }
}
