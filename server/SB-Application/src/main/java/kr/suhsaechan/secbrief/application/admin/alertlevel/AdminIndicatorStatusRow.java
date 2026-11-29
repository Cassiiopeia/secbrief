package kr.suhsaechan.secbrief.application.admin.alertlevel;

import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.dto.InternationalIndicatorResponse;
import kr.suhsaechan.secbrief.advisory.indicator.InternationalAlertIndicatorFailure;

/**
 * 해외 지표 1행: 지표 코드, 단계 값(못 읽었으면 null)·위치, 마지막으로 읽은 시각, 설명 페이지, 마지막 실패(사유·시각, 없으면 null), 상태
 */
public record AdminIndicatorStatusRow(String code, String level, int levelStep, int levelCount, Instant checkedAt,
                                      String sourceUrl, String failureReason, Instant failedAt,
                                      AdminIndicatorStatus status) {

    public static AdminIndicatorStatusRow of(InternationalIndicatorResponse indicator,
                                             InternationalAlertIndicatorFailure latestFailure) {
        Instant failedAt = latestFailure == null ? null : latestFailure.failedAt();
        return new AdminIndicatorStatusRow(indicator.code().name(), indicator.level(), indicator.levelStep(),
                indicator.levelCount(), indicator.checkedAt(), indicator.sourceUrl(),
                latestFailure == null ? null : latestFailure.failureReason(), failedAt,
                AdminIndicatorStatus.of(indicator.checkedAt(), failedAt));
    }

    public boolean isFailing() {
        return status == AdminIndicatorStatus.FAILING;
    }
}
