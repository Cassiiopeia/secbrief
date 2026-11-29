package kr.suhsaechan.secbrief.application.admin.alertlevel;

import java.time.Instant;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 해외 지표 읽기 상태 3개: 표시 이름, 배지 색 (admin-ui toneBadge)
 */
@Getter
@RequiredArgsConstructor
public enum AdminIndicatorStatus {
    HEALTHY("정상", "success"),
    FAILING("실패 중", "error"),
    NOT_CHECKED("확인 전", "ghost");

    private final String label;
    private final String tone;

    /**
     * 마지막으로 읽은 시각 <-> 마지막 실패 시각 (없으면 null): 실패가 더 늦으면 실패 중
     */
    public static AdminIndicatorStatus of(Instant checkedAt, Instant failedAt) {
        if (failedAt != null && (checkedAt == null || failedAt.isAfter(checkedAt))) {
            return FAILING;
        }
        return checkedAt == null ? NOT_CHECKED : HEALTHY;
    }
}
