package kr.suhsaechan.secbrief.member.account;

import java.time.Instant;

/**
 * 실패한 공급자 정리 1건 (provider_cleanup_failure): 관리자 화면에서 다시 시도
 */
public record ProviderCleanupFailure(long id, String firebaseUid, ProviderCleanupTask task, int attemptCount,
                                     Instant failedAt) {
}
