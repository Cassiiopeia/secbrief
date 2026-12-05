package kr.suhsaechan.secbrief.application.account;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import kr.suhsaechan.secbrief.member.account.Account;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 계정 상태 조회 (앱 시작·앞으로 올 때): 정리 예정 안내 판정(이전 마지막 접속 기준, 1번) > 마지막 접속 갱신 > 상태
 * 앱을 열면 계정 유지 > 응답 날짜는 "이번 방문으로 취소된 정리 예정일" (cancelledDeletionOn)
 */
@Service
@RequiredArgsConstructor
public class AccountStateService {

    private final SignedInAccountFinder signedInAccountFinder;
    private final AccountStateReader accountStateReader;
    private final Clock clock;

    @Transactional
    public MeStateResponse findState(SignedInUser signedInUser) {
        Instant now = clock.instant();
        Account account = signedInAccountFinder.requireAccount(signedInUser);
        Optional<LocalDate> deletionNoticeDate = InactiveAccountPolicy.findDeletionNoticeDate(account.getLastSeenAt(),
                account.getDeletionNoticeShownAt(), now);
        account.markSeen(now);
        deletionNoticeDate.ifPresent(noticeDate -> account.markDeletionNoticeShown(now));
        return MeStateResponse.of(accountStateReader.readState(account), deletionNoticeDate.orElse(null));
    }
}
