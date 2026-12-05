package kr.suhsaechan.secbrief.application.errorwatch;

import java.time.Instant;

/** 기간 안 같은 오류 합계 1줄 (관리자 화면·감시 근거) */
public record ServerErrorSummaryRow(ServerErrorKind kind, String origin, String summary, long errorCount,
                                    Instant lastSeenAt) {

    public boolean isHttpResponse() {
        return kind == ServerErrorKind.HTTP_5XX;
    }
}
