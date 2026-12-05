package kr.suhsaechan.secbrief.application.account;

import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 계정 찾기 (uid > 계정, 계정을 만드는 곳은 로그인 하나): /api/v1/me/** 는 없으면 ACCOUNT_NOT_FOUND, 기기 API 는 없으면 비로그인 취급
 */
@Component
@RequiredArgsConstructor
public class SignedInAccountFinder {

    private final AccountRepository accountRepository;

    /** 로그인 토큰이 있으면 그 계정 id (토큰 없음·계정 없음은 null) */
    public Long findAccountId(SignedInUser signedInUser) {
        return signedInUser == null ? null
                : accountRepository.findByFirebaseUid(signedInUser.firebaseUid()).map(Account::getId).orElse(null);
    }

    public Account requireAccount(SignedInUser signedInUser) {
        return accountRepository.findByFirebaseUid(signedInUser.firebaseUid())
                .orElseThrow(() -> new CustomException(ErrorCode.ACCOUNT_NOT_FOUND));
    }
}
