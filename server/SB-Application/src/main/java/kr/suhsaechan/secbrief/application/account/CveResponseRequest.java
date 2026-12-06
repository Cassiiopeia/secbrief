package kr.suhsaechan.secbrief.application.account;

import jakarta.validation.constraints.NotNull;
import kr.suhsaechan.secbrief.member.constant.CveResponseStatus;

/**
 * CVE 대응 상태 남기기 요청: 확인함·조치함·해당 없음 중 하나 (메모 없음)
 */
public record CveResponseRequest(@NotNull CveResponseStatus status) {
}
