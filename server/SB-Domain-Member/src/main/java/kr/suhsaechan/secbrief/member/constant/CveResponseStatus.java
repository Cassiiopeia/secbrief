package kr.suhsaechan.secbrief.member.constant;

/**
 * CVE 대응 기록 상태 (이름이 그대로 API 값·DB 값): CHECKED 확인함, ACTIONED 조치함, NOT_APPLICABLE 해당 없음
 */
public enum CveResponseStatus {
    CHECKED,
    ACTIONED,
    NOT_APPLICABLE
}
