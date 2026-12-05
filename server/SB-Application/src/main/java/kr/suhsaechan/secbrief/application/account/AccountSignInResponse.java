package kr.suhsaechan.secbrief.application.account;

/**
 * 로그인 결과: 계정 + 합친 상태
 */
public record AccountSignInResponse(SignedInAccountResponse account, AccountStateResponse mergedState) {
}
