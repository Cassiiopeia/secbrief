package kr.suhsaechan.secbrief.application.errorwatch;

import java.time.Instant;

/** 기간 안 같은 오류 합계 1줄 (관리자 화면·감시 근거) */
public record ServerErrorSummaryRow(ServerErrorKind kind, String origin, String summary, long errorCount,
                                    Instant lastSeenAt) {

    /** 화면의 종류 이름 */
    public String kindLabel() {
        return switch (kind) {
            case ERROR_LOG -> "ERROR 로그";
            case HTTP_5XX -> "5xx 응답";
            case SCHEDULED_TASK -> "스케줄 작업 실패";
        };
    }
}
