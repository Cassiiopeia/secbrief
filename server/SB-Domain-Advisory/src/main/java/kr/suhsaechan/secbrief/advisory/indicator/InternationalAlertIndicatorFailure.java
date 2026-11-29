package kr.suhsaechan.secbrief.advisory.indicator;

import java.time.Instant;

/**
 * 해외 지표 마지막 읽기 실패 1건: 사유(ErrorCode 이름 또는 UNKNOWN_LEVEL), 실패 시각
 */
public record InternationalAlertIndicatorFailure(String failureReason, Instant failedAt) {
}
