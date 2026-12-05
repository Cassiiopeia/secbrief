package kr.suhsaechan.secbrief.application.account;

import com.fasterxml.jackson.annotation.JsonProperty;
import kr.suhsaechan.secbrief.member.account.AccountProvider;

/**
 * 로그인한 계정: 번호, 이번 로그인 공급자, 이번에 만든 계정인지, 기기 값 옮기기에 답했는지
 */
public record SignedInAccountResponse(long id, AccountProvider provider,
                                      @JsonProperty("isNewAccount") boolean isNewAccount,
                                      @JsonProperty("isDeviceStateMergeAnswered") boolean isDeviceStateMergeAnswered) {
}
