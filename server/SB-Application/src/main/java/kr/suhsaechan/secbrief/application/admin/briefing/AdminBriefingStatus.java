package kr.suhsaechan.secbrief.application.admin.briefing;

import kr.suhsaechan.secbrief.advisory.entity.ArticleSummaryState;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 관리자 화면 요약 상태 5개 (SummaryStatus + 브리핑 유무, 숨긴 브리핑도 브리핑 완료): 표시 이름, 배지 색 (admin-ui toneBadge)
 */
@Getter
@RequiredArgsConstructor
public enum AdminBriefingStatus {
    PENDING("요약 대기", "info"),
    BRIEF("브리핑 완료", "success"),
    LEGACY_ONLY("이전 구조만", "warning"),
    FAILED("실패", "error"),
    NO_INPUT("입력 없음", "ghost");

    private final String label;
    private final String tone;

    public static AdminBriefingStatus of(ArticleSummaryState summaryState) {
        return switch (summaryState.getStatus()) {
            case PENDING -> PENDING;
            case DONE -> summaryState.hasStoredBrief() ? BRIEF : LEGACY_ONLY;
            case FAILED -> FAILED;
            case NONE -> NO_INPUT;
        };
    }
}
