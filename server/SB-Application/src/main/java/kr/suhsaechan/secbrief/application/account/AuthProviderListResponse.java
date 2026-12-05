package kr.suhsaechan.secbrief.application.account;

import java.util.List;
import kr.suhsaechan.secbrief.member.account.AccountProvider;

/**
 * GET /api/v1/auth/providers: 보일 로그인 공급자 (표시 순서)
 */
public record AuthProviderListResponse(List<AccountProvider> providers) {
}
