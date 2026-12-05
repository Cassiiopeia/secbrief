package kr.suhsaechan.secbrief.application.account;

import java.time.Clock;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.account.KakaoFirebaseUid;
import kr.suhsaechan.secbrief.member.account.ProviderCleanupFailure;
import kr.suhsaechan.secbrief.member.account.ProviderCleanupFailureRepository;
import kr.suhsaechan.secbrief.member.account.ProviderCleanupTask;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 계정 삭제 뒤 공급자 정리: Firebase 사용자 삭제(3번 시도), 카카오 연결 끊기 > 실패는 기록하고 관리자가 다시 시도
 * 실패해도 계정 삭제는 유지. DB 트랜잭션 밖에서 부름 (외부 호출). uid 는 로그에 남기지 않음
 * 카카오 연결 끊기 호출은 어드민 키 교체(#273) 뒤에 붙임: 지금은 대기 항목으로만 기록
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProviderAccountCleanupService {

    static final int MAXIMUM_ATTEMPT_COUNT = 3;

    private final FirebaseUserRemover firebaseUserRemover;
    private final ProviderCleanupFailureRepository providerCleanupFailureRepository;
    private final ApiUsageCounter apiUsageCounter;
    private final Clock clock;

    /** 삭제한 계정 1개 정리 > Firebase 사용자를 지웠는지 */
    public boolean cleanUp(String firebaseUid) {
        if (KakaoFirebaseUid.isKakaoUid(firebaseUid)) {
            recordFailure(firebaseUid, ProviderCleanupTask.KAKAO_UNLINK, 0);
        }
        boolean isFirebaseUserDeleted = deleteFirebaseUser(firebaseUid);
        if (!isFirebaseUserDeleted) {
            recordFailure(firebaseUid, ProviderCleanupTask.FIREBASE_USER_DELETE,
                    firebaseUserRemover.isConfigured() ? MAXIMUM_ATTEMPT_COUNT : 0);
        }
        return isFirebaseUserDeleted;
    }

    /** 정리를 시작도 못 끝낸 계정: 남은 작업을 시도 0번으로 기록 (관리자 다시 시도) */
    public void recordUnfinished(String firebaseUid) {
        if (KakaoFirebaseUid.isKakaoUid(firebaseUid)) {
            recordFailure(firebaseUid, ProviderCleanupTask.KAKAO_UNLINK, 0);
        }
        recordFailure(firebaseUid, ProviderCleanupTask.FIREBASE_USER_DELETE, 0);
    }

    /** 관리자 다시 시도: 성공하면 기록 삭제 > 성공했는지 (없는 번호 PROVIDER_CLEANUP_FAILURE_NOT_FOUND) */
    public boolean retry(long failureId) {
        ProviderCleanupFailure failure = providerCleanupFailureRepository.findById(failureId)
                .orElseThrow(() -> new CustomException(ErrorCode.PROVIDER_CLEANUP_FAILURE_NOT_FOUND));
        // 카카오 연결 끊기는 아직 호출하지 않음 (#273)
        boolean isDone = failure.task() == ProviderCleanupTask.FIREBASE_USER_DELETE && deleteFirebaseUser(failure.firebaseUid());
        if (isDone) {
            providerCleanupFailureRepository.deleteById(failureId);
        } else if (failure.task() == ProviderCleanupTask.FIREBASE_USER_DELETE) {
            recordFailure(failure.firebaseUid(), failure.task(), firebaseUserRemover.isConfigured() ? MAXIMUM_ATTEMPT_COUNT : 0);
        }
        return isDone;
    }

    private boolean deleteFirebaseUser(String firebaseUid) {
        if (!firebaseUserRemover.isConfigured()) {
            log.warn("[provider cleanup] skipped : firebase service account missing");
            return false;
        }
        for (int attempt = 1; attempt <= MAXIMUM_ATTEMPT_COUNT; attempt++) {
            try {
                firebaseUserRemover.deleteUser(firebaseUid);
                return true;
            } catch (RuntimeException exception) {
                log.warn("[provider cleanup] failed 502 : task=firebase user delete, attempt={}, cause={}", attempt,
                        exception.getClass().getSimpleName());
            }
        }
        return false;
    }

    private void recordFailure(String firebaseUid, ProviderCleanupTask task, int attemptCount) {
        providerCleanupFailureRepository.record(firebaseUid, task, attemptCount, clock.instant());
        apiUsageCounter.increment(ApiUsageGroup.ACCOUNT_PROVIDER_CLEANUP_FAILED);
    }
}
