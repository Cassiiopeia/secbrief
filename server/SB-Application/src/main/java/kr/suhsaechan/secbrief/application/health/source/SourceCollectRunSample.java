package kr.suhsaechan.secbrief.application.health.source;

import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.entity.CollectRun;
import kr.suhsaechan.secbrief.advisory.entity.CollectRunCounts;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;

/**
 * 끝난 수집 1회 판정 재료: 시작·끝 시각, 성공 여부, 새 글·합친 글·받은 항목·못 읽은 항목 수, 응답 코드, 에러 코드
 * 항목 수·응답 코드는 V0.18.3 이전 기록·이전 서버가 끝낸 기록이면 null (판정에서 뺌)
 */
public record SourceCollectRunSample(Instant startedAt, Instant finishedAt, boolean isSuccess, int newCount,
                                     Integer mergedCount, Integer fetchedCount, Integer rejectedCount, Integer httpStatus,
                                     String errorCode) {

    public boolean isNotModified() {
        return httpStatus != null && httpStatus == CollectRunCounts.HTTP_STATUS_NOT_MODIFIED;
    }

    public boolean isFormatError() {
        return !isSuccess && ErrorCode.FEED_PARSE_ERROR.name().equals(errorCode);
    }

    public boolean isInterrupted() {
        return !isSuccess && CollectRun.INTERRUPTED_ERROR_CODE.equals(errorCode);
    }

    /** 실패율에 세는 실패 (형식 오류는 형식 변경 감시, 배포 중단은 정상 전환이라 뺌. 연속 실패는 형식 오류도 셈) */
    public boolean isCountedFailure() {
        return !isSuccess && !isFormatError() && !isInterrupted();
    }

    /** 항목 수를 읽을 수 있는 본문 받은 성공 (304·이전 기록 제외) */
    public boolean hasFetchedItems() {
        return isSuccess && !isNotModified() && fetchedCount != null && rejectedCount != null;
    }
}
