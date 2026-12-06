package kr.suhsaechan.secbrief.application.account;

import java.time.Instant;
import kr.suhsaechan.secbrief.member.constant.CveResponseStatus;

/**
 * 대응 상태 남긴 결과: CVE ID, 지금 상태, 바꾼 시각
 */
public record CveResponseResponse(String cveId, CveResponseStatus status, Instant updatedAt) {
}
