package kr.suhsaechan.secbrief.application.account;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 로그인 결과: 계정 + 합친 상태 + 이 로그인으로 푸시 기기를 연결했으면 해제 키 (앱이 보안 저장소에 보관)
 */
public record AccountSignInResponse(SignedInAccountResponse account, AccountStateResponse mergedState,
                                    @JsonInclude(JsonInclude.Include.NON_NULL) String unlinkKey) {
}
