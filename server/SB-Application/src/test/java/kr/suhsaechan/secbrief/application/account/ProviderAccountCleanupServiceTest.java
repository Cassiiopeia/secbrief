package kr.suhsaechan.secbrief.application.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.member.account.ProviderCleanupFailure;
import kr.suhsaechan.secbrief.member.account.ProviderCleanupFailureRepository;
import kr.suhsaechan.secbrief.member.account.ProviderCleanupTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 삭제 뒤 공급자 정리: 카카오 연결 끊기 성공·실패·설정 없음, 다시 시도, Firebase 삭제는 항상 진행
 */
class ProviderAccountCleanupServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-05T00:00:00Z");
    private static final String KAKAO_UID = "kakao:12345";

    private final FirebaseUserRemover firebaseUserRemover = mock(FirebaseUserRemover.class);
    private final KakaoUnlinker kakaoUnlinker = mock(KakaoUnlinker.class);
    private final ProviderCleanupFailureRepository repository = mock(ProviderCleanupFailureRepository.class);
    private final ProviderAccountCleanupService service = new ProviderAccountCleanupService(firebaseUserRemover,
            kakaoUnlinker, repository, mock(ApiUsageCounter.class), Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void configure() {
        when(firebaseUserRemover.isConfigured()).thenReturn(true);
        when(kakaoUnlinker.isKakaoUnlinkConfigured()).thenReturn(true);
    }

    @Test
    void unlinksKakaoMemberBeforeDeletingFirebaseUser() {
        assertThat(service.cleanUp(KAKAO_UID)).isTrue();

        verify(kakaoUnlinker).unlink("12345");
        verify(firebaseUserRemover).deleteUser(KAKAO_UID);
        verify(repository, never()).record(anyString(), any(), anyInt(), any());
    }

    @Test
    void recordsKakaoFailureAfterThreeAttemptsAndStillDeletesFirebaseUser() {
        doThrow(new IllegalStateException("rejected")).when(kakaoUnlinker).unlink("12345");

        assertThat(service.cleanUp(KAKAO_UID)).isTrue();

        verify(kakaoUnlinker, times(3)).unlink("12345");
        verify(repository).record(KAKAO_UID, ProviderCleanupTask.KAKAO_UNLINK, 3, NOW);
        verify(firebaseUserRemover).deleteUser(KAKAO_UID);
    }

    @Test
    void recordsWithoutAttemptWhenAdminKeyIsMissing() {
        when(kakaoUnlinker.isKakaoUnlinkConfigured()).thenReturn(false);

        service.cleanUp(KAKAO_UID);

        verify(kakaoUnlinker, never()).unlink(anyString());
        verify(repository).record(KAKAO_UID, ProviderCleanupTask.KAKAO_UNLINK, 0, NOW);
    }

    @Test
    void skipsKakaoForOtherProviders() {
        service.cleanUp("google-uid");

        verify(kakaoUnlinker, never()).unlink(anyString());
    }

    @Test
    void retryRemovesRecordWhenKakaoUnlinkSucceeds() {
        when(repository.findById(7L)).thenReturn(Optional.of(
                new ProviderCleanupFailure(7L, KAKAO_UID, ProviderCleanupTask.KAKAO_UNLINK, 0, NOW)));

        assertThat(service.retry(7L)).isTrue();

        verify(kakaoUnlinker).unlink("12345");
        verify(repository).deleteById(7L);
        verify(firebaseUserRemover, never()).deleteUser(anyString());
    }
}
