package kr.suhsaechan.secbrief.application.account;

import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * /api/v1/me/** 계정 찾기: uid > 계정, 없으면 ACCOUNT_NOT_FOUND (계정을 다시 만드는 곳은 로그인 하나)
 */
@Component
@RequiredArgsConstructor
public class SignedInAccountFinder {

    private final AccountRepository accountRepository;

    public Account requireAccount(SignedInUser signedInUser) {
        return accountRepository.findByFirebaseUid(signedInUser.firebaseUid())
                .orElseThrow(() -> new CustomException(ErrorCode.ACCOUNT_NOT_FOUND));
    }
}
