package kr.suhsaechan.secbrief.application.admin.paper;

import kr.suhsaechan.secbrief.advisory.constant.PaperAbstractUse;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.constant.CollectStatus;

/**
 * 논문 출처 1행: 설정(코드, 이름, 켜짐, 주기) + 마지막 수집(시각, 상태) + 최근 실패 + 논문 수 + 빠진 설정 안내 + 초록 사용 범위
 * admin-ui sourceStatusBadge 조각이 isEnabled·isLastCollectFailed·lastStatus·lastStatusLabel 을 읽음
 */
public record AdminPaperSourceRow(
        long id,
        String code,
        String displayName,
        boolean isEnabled,
        int intervalMinutes,
        Instant lastCollectedAt,
        CollectStatus lastStatus,
        String lastStatusLabel,
        String lastFailureReason,
        Instant lastFailedAt,
        long paperCount,
        // 수집에 필요한 설정이 빠졌으면 안내 문구 (예: KCI 키가 필요해요), 없으면 null
        String missingSettingMessage,
        // 초록 사용 범위 (약관 확인 전 제목·링크만)
        PaperAbstractUse paperAbstractUse
) {

    public boolean isLastCollectFailed() {
        return lastStatus == CollectStatus.FAILED;
    }

    public boolean hasMissingSetting() {
        return missingSettingMessage != null;
    }
}
