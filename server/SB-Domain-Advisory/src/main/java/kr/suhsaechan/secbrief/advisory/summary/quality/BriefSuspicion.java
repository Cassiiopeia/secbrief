package kr.suhsaechan.secbrief.advisory.summary.quality;

import kr.suhsaechan.secbrief.advisory.summary.SummaryInputHash;

/**
 * 의심 1건: 사유, 걸린 필드(화면 이름), 걸린 값(브리핑 글 그대로), 근거(원문 쪽 값, 없으면 null)
 * 검토 큐 근거 키·예시 글로 바뀜 (같은 브리핑의 같은 의심은 한 번만 셈)
 */
public record BriefSuspicion(BriefSuspicionKind kind, String fieldLabel, String value, String groundingNote) {

    // 근거 키 = 사유 + 값 해시 앞 12자 (review_item_evidence.evidence_key 64자 안, 필드가 달라도 같은 값이면 같은 근거 #184)
    private static final int EVIDENCE_HASH_LENGTH = 12;
    // 예시 글의 값 최대 길이 (예시 글 200자 안)
    private static final int MAXIMUM_SAMPLE_VALUE_LENGTH = 60;

    /** 검토 큐 근거 키 (예: VERSION_NOT_IN_SOURCE:3fa1c09e2b7d) */
    public String toEvidenceKey() {
        return kind.name() + ":" + SummaryInputHash.of(value).substring(0, EVIDENCE_HASH_LENGTH);
    }

    /** 검토 큐 예시 글 (예: [버전] 영향 대상 조건 「2.4.9」 · 원문·사실 값에 없음) */
    public String toSampleText() {
        String shownValue = value.length() <= MAXIMUM_SAMPLE_VALUE_LENGTH ? value
                : value.substring(0, MAXIMUM_SAMPLE_VALUE_LENGTH) + "…";
        String note = groundingNote == null ? "원문·사실 값에 없음" : groundingNote;
        return "[" + kind.getLabel() + "] " + fieldLabel + " 「" + shownValue + "」 · " + note;
    }
}
