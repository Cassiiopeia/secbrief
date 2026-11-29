package kr.suhsaechan.secbrief.advisory.epss;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * FIRST EPSS 1건 (원문 값 그대로): CVE, 점수 0~1 (30일 안 악용 확률), 백분위 0~1, 기준일
 */
public record EpssScore(String cveId, BigDecimal score, BigDecimal percentile, LocalDate scoredOn) {
}
