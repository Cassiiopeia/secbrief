package kr.suhsaechan.secbrief.advisory.summary.quality;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 점검 결과 1건: 범위(원문 글까지 / 사실 값만) + 의심 목록 (비면 문제 없음)
 */
public record BriefQualityReport(BriefCheckScope scope, List<BriefSuspicion> suspicions) {

    public boolean isSuspicious() {
        return !suspicions.isEmpty();
    }

    /** 의심 사유 code 목록 (중복 없음, 쉼표 구분: brief_quality_check.suspicion_kinds) */
    public String toKindCodes() {
        return suspicions.stream().map(suspicion -> suspicion.kind().name()).distinct().collect(Collectors.joining(","));
    }
}
