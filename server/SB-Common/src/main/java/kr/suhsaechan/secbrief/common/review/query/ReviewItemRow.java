package kr.suhsaechan.secbrief.common.review.query;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.common.review.ReviewItemStatus;

/**
 * 검토 대상 1행 (화면용): 종류 code·배지 이름·근거 단위·추천 기준·무시 기한(일), 대상 키, 표기, 나온 곳, 상태·처리 결과, 근거 수, 예시(최근 3개), 처음·마지막 본 때, 처리 때·무시 기한
 */
public record ReviewItemRow(long id, String kindCode, String kindShortName, String evidenceUnit, int recommendEvidenceCount,
                            Integer kindIgnoreDays, String targetKey,
                            String displayName, String origin, ReviewItemStatus status, String resolutionAction,
                            String resolvedTarget, String resolvedBy, long evidenceCount, List<String> sampleTexts,
                            Instant firstSeenAt, Instant lastSeenAt, Instant resolvedAt, Instant ignoredUntil) {

    /** 근거가 추천 기준 이상인지 (대기 표에서 위에 띄움) */
    public boolean isRecommended() {
        return evidenceCount >= recommendEvidenceCount;
    }

    public boolean isIgnored() {
        return status == ReviewItemStatus.IGNORED;
    }
}
