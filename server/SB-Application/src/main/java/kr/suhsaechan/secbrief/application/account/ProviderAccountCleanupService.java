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
 * 계정 삭제 뒤 공급자 정리: 카카오 연결 끊기, Firebase 사용자 삭제 (작업마다 3번 시도) > 실패는 기록하고 관리자가 다시 시도
 * 실패해도 계정 삭제는 유지. DB 트랜잭션 밖에서 부름 (외부 호출). uid 는 로그에 남기지 않음
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProviderAccountCleanupService {

    static final int MAXIMUM_ATTEMPT_COUNT = 3;

    private final FirebaseUserRemover firebaseUserRemover;
    private final KakaoUnlinker kakaoUnlinker;
    private final ProviderCleanupFailureRepository providerCleanupFailureRepository;
    private final ApiUsageCounter apiUsageCounter;
    private final Clock clock;

    /** 삭제한 계정 1개 정리 > Firebase 사용자를 지웠는지 */
    public boolean cleanUp(String firebaseUid) {
        if (KakaoFirebaseUid.isKakaoUid(firebaseUid)) {
            runOrRecord(firebaseUid, ProviderCleanupTask.KAKAO_UNLINK);
        }
        return runOrRecord(firebaseUid, ProviderCleanupTask.FIREBASE_USER_DELETE);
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
        boolean isDone = runOrRecord(failure.firebaseUid(), failure.task());
        if (isDone) {
            providerCleanupFailureRepository.deleteById(failureId);
        }
        return isDone;
    }

    // 작업 1개 실행 > 실패하면 기록 (설정이 없으면 시도 0번)
    private boolean runOrRecord(String firebaseUid, ProviderCleanupTask task) {
        boolean isConfigured = switch (task) {
            case FIREBASE_USER_DELETE -> firebaseUserRemover.isConfigured();
            case KAKAO_UNLINK -> kakaoUnlinker.isKakaoUnlinkConfigured();
        };
        boolean isDone = isConfigured && attempt(task, () -> run(firebaseUid, task));
        if (!isConfigured) {
            log.warn("[provider cleanup] skipped : setting missing, task={}", task);
        }
        if (!isDone) {
            recordFailure(firebaseUid, task, isConfigured ? MAXIMUM_ATTEMPT_COUNT : 0);
        }
        return isDone;
    }

    private void run(String firebaseUid, ProviderCleanupTask task) {
        switch (task) {
            case FIREBASE_USER_DELETE -> firebaseUserRemover.deleteUser(firebaseUid);
            case KAKAO_UNLINK -> kakaoUnlinker.unlink(KakaoFirebaseUid.toMemberId(firebaseUid));
        }
    }

    private boolean attempt(ProviderCleanupTask task, Runnable call) {
        for (int attempt = 1; attempt <= MAXIMUM_ATTEMPT_COUNT; attempt++) {
            try {
                call.run();
                return true;
            } catch (RuntimeException exception) {
                log.warn("[provider cleanup] failed 502 : task={}, attempt={}, cause={}", task, attempt,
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
